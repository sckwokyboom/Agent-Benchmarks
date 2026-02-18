package dev.codefixes.bench.runner;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.codefixes.bench.augmentation.AugmentationProcessor;
import dev.codefixes.bench.core.config.RunConfig;
import dev.codefixes.bench.core.model.AugmentationRecord;
import dev.codefixes.bench.core.model.GenerationRecord;
import dev.codefixes.bench.core.model.MaskingRecord;
import dev.codefixes.bench.core.model.MetricsRecord;
import dev.codefixes.bench.core.model.ProjectFingerprint;
import dev.codefixes.bench.core.model.RetrievalRecord;
import dev.codefixes.bench.core.model.RunManifest;
import dev.codefixes.bench.core.model.SampleRecord;
import dev.codefixes.bench.core.model.StageName;
import dev.codefixes.bench.core.model.StageOutputRecord;
import dev.codefixes.bench.core.pipeline.StageContext;
import dev.codefixes.bench.core.plugin.PluginRegistry;
import dev.codefixes.bench.core.util.CanonicalJson;
import dev.codefixes.bench.core.util.ConfigIO;
import dev.codefixes.bench.core.util.EnvironmentFingerprintCollector;
import dev.codefixes.bench.core.util.HashUtils;
import dev.codefixes.bench.core.util.JsonMappers;
import dev.codefixes.bench.core.util.ProjectFingerprintCalculator;
import dev.codefixes.bench.dataset.DatasetGenerator;
import dev.codefixes.bench.dataset.MaskingStageProcessor;
import dev.codefixes.bench.io.artifact.ArtifactWriter;
import dev.codefixes.bench.io.artifact.JsonlZstdArtifactReader;
import dev.codefixes.bench.io.artifact.JsonlZstdArtifactWriter;
import dev.codefixes.bench.io.artifact.JsonlZstdDirectoryReader;
import dev.codefixes.bench.io.artifact.RotatingJsonlZstdWriter;
import dev.codefixes.bench.io.blob.BlobGatewayAdapter;
import dev.codefixes.bench.io.blob.BlobStore;
import dev.codefixes.bench.io.blob.FileSystemBlobStore;
import dev.codefixes.bench.io.resume.StageResumeState;
import dev.codefixes.bench.io.util.ArtifactPaths;
import dev.codefixes.bench.llm.GenerationProcessor;
import dev.codefixes.bench.metrics.DefaultCompilerProbe;
import dev.codefixes.bench.metrics.MetricsProcessor;
import dev.codefixes.bench.retrieval.DefaultLeakageFilter;
import dev.codefixes.bench.retrieval.LuceneProjectIndexer;
import dev.codefixes.bench.retrieval.LuceneRetrievalProcessor;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

public class BenchmarkRunnerService {
    private static final long MAX_RECORDS_PER_PART = 10_000;
    private static final long MAX_BYTES_PER_PART = 128L * 1024 * 1024;

    private final ObjectMapper mapper = JsonMappers.json();
    private final DatasetGenerator datasetGenerator = new DatasetGenerator();
    private final MaskingStageProcessor maskingProcessor = new MaskingStageProcessor();
    private final LuceneProjectIndexer luceneProjectIndexer = new LuceneProjectIndexer();
    private final LuceneRetrievalProcessor luceneRetrievalProcessor = new LuceneRetrievalProcessor(new DefaultLeakageFilter());
    private final AugmentationProcessor augmentationProcessor = new AugmentationProcessor();
    private final GenerationProcessor generationProcessor = new GenerationProcessor(mapper);
    private final MetricsProcessor metricsProcessor = new MetricsProcessor(new DefaultCompilerProbe());
    private final ManifestStore manifestStore = new ManifestStore();
    private Path activeManifestPath;

    public RunManifest run(Path configPath, RunnerOptions cliOptions) throws Exception {
        RunConfig config = ConfigIO.load(configPath);
        RunConfig merged = merge(config, cliOptions);

        String runId = cliOptions.runId() != null ? cliOptions.runId() : UUID.randomUUID().toString();
        Path runDir = ArtifactPaths.runDir(merged.execution.outputPath(), runId);
        Files.createDirectories(runDir);

        BlobStore blobStore = new FileSystemBlobStore(ArtifactPaths.blobs(runDir));
        ProjectFingerprint projectFingerprint = ProjectFingerprintCalculator.calculate(
                Path.of(merged.dataset.projectPath),
                blobStore::put
        );

        String benchmarkCommit = detectBenchmarkCommit();
        String runFingerprint = HashUtils.sha256Hex(
                CanonicalJson.canonicalString(merged)
                        + "|" + CanonicalJson.canonicalString(projectFingerprint)
                        + "|" + benchmarkCommit
        );

        RunManifest manifest = new RunManifest(
                runId,
                runFingerprint,
                projectFingerprint,
                EnvironmentFingerprintCollector.collect(merged.execution.ramLimitMb, benchmarkCommit),
                Instant.now(),
                new LinkedHashMap<>()
        );

        activeManifestPath = ArtifactPaths.manifest(runDir);
        manifestStore.write(activeManifestPath, manifest);
        ConfigIO.save(ArtifactPaths.config(runDir), merged);

        StageContext context = new StageContext(
                runId,
                runDir,
                Path.of(merged.dataset.projectPath),
                merged,
                projectFingerprint,
                new BlobGatewayAdapter(blobStore),
                mapper,
                new PluginRegistry()
        );

        Path reuseRunDir = merged.execution.reuseFromRun == null
                ? null
                : ArtifactPaths.runDir(merged.execution.outputPath(), merged.execution.reuseFromRun);
        if (reuseRunDir != null && reuseRunDir.equals(runDir)) {
            reuseRunDir = null;
        }

        if (merged.execution.startFromStage != StageName.DATASET && reuseRunDir == null) {
            if (!Files.exists(ArtifactPaths.datasetRaw(runDir))) {
                throw new IllegalArgumentException("start-from-stage requires --reuse-from-run or existing artifacts");
            }
        }

        StageFingerprints fps = buildFingerprints(merged);

        Path datasetPath = runDatasetStage(context, reuseRunDir, manifest, fps.datasetFp);
        if (merged.execution.shuffle) {
            Path shuffled = runDir.resolve("dataset").resolve("raw_samples_shuffled.jsonl.zst");
            new DeterministicShuffler(mapper).shuffle(datasetPath, shuffled, merged.execution.shuffleSeed, merged.execution.shuffleBuckets);
            datasetPath = shuffled;
            Map<String, Object> summary = new LinkedHashMap<>();
            summary.put("shuffled", true);
            summary.put("input", datasetPath.toString());
            manifest.stageSummaries().put("shuffle", summary);
            manifestStore.write(activeManifestPath, manifest);
        }

        Path maskingDir = runMaskingStage(context, datasetPath, reuseRunDir, manifest, fps.maskingFp);
        Path retrievingDir = runRetrievalStage(context, maskingDir, reuseRunDir, manifest, fps.retrievalFp);
        Path augmentationDir = runAugmentationStage(context, retrievingDir, reuseRunDir, manifest, fps.augmentationFp);
        Path generationDir = runGenerationStage(context, augmentationDir, reuseRunDir, manifest, fps.generationFp);
        runMetricsStage(context, generationDir, reuseRunDir, manifest, fps.metricsFp);

        manifestStore.write(activeManifestPath, manifest);
        return manifest;
    }

    private RunConfig merge(RunConfig config, RunnerOptions options) {
        RunConfig merged = config;
        if (options.resume()) {
            merged.execution.resume = true;
        }
        if (options.startFromStage() != null) {
            merged.execution.startFromStage = options.startFromStage();
        }
        if (options.reuseFromRun() != null && !options.reuseFromRun().isBlank()) {
            merged.execution.reuseFromRun = options.reuseFromRun();
        }
        return merged;
    }

    private Path runDatasetStage(StageContext context,
                                 Path reuseRunDir,
                                 RunManifest manifest,
                                 String stageFingerprint) throws Exception {
        Path datasetPath = ArtifactPaths.datasetRaw(context.runDir());
        Files.createDirectories(datasetPath.getParent());

        if (canReuseDataset(reuseRunDir, stageFingerprint)) {
            Path source = ArtifactPaths.datasetRaw(reuseRunDir);
            Files.copy(source, datasetPath, StandardCopyOption.REPLACE_EXISTING);
            stageSummary(manifest, StageName.DATASET.id(), 0, 0, true, stageFingerprint);
            return datasetPath;
        }

        if (skipExecution(StageName.DATASET, context.runConfig().execution.startFromStage)) {
            if (!Files.exists(datasetPath)) {
                throw new IllegalStateException("Dataset artifact missing for start-from-stage");
            }
            stageSummary(manifest, StageName.DATASET.id(), 0, 0, false, stageFingerprint);
            return datasetPath;
        }

        try (JsonlZstdArtifactWriter<SampleRecord> writer = new JsonlZstdArtifactWriter<>(datasetPath, mapper)) {
            long written = datasetGenerator.generate(context, stageFingerprint, writer);
            stageSummary(manifest, StageName.DATASET.id(), written, 0, false, stageFingerprint);
        }
        return datasetPath;
    }

    private Path runMaskingStage(StageContext context,
                                 Path datasetPath,
                                 Path reuseRunDir,
                                 RunManifest manifest,
                                 String stageFingerprint) throws Exception {
        Path stageDir = ArtifactPaths.stageDir(context.runDir(), StageName.MASKING.id());
        if (canReuseStageDir(reuseRunDir, StageName.MASKING.id(), stageFingerprint, MaskingRecord.class)) {
            copyDirectory(ArtifactPaths.stageDir(reuseRunDir, StageName.MASKING.id()), stageDir);
            stageSummary(manifest, StageName.MASKING.id(), 0, 0, true, stageFingerprint);
            return stageDir;
        }
        if (skipExecution(StageName.MASKING, context.runConfig().execution.startFromStage)) {
            if (!Files.exists(stageDir)) {
                throw new IllegalStateException("Masking artifact missing for start-from-stage");
            }
            stageSummary(manifest, StageName.MASKING.id(), 0, 0, false, stageFingerprint);
            return stageDir;
        }

        prepareStageDirectory(stageDir, context.runConfig().execution.resume);
        StageResumeState state = new StageResumeState(stageDir);
        state.loadOrRebuild(stageDir, MaskingRecord.class, mapper);

        StageRunStats stats = new StageRunStats();
        try (RotatingJsonlZstdWriter<MaskingRecord> rawWriter = new RotatingJsonlZstdWriter<>(stageDir, mapper, MAX_RECORDS_PER_PART, MAX_BYTES_PER_PART);
             ResumeAwareWriter<MaskingRecord> writer = new ResumeAwareWriter<>(rawWriter, state, context.runConfig().execution.resume, stats)) {
            processFileInBatches(datasetPath, SampleRecord.class, context.runConfig().execution.batchSize,
                    batch -> maskingProcessor.process(batch, stageFingerprint, context, writer));
        } finally {
            state.close();
        }

        stageSummary(manifest, StageName.MASKING.id(), stats.written.get(), stats.skipped.get(), false, stageFingerprint);
        return stageDir;
    }

    private Path runRetrievalStage(StageContext context,
                                   Path maskingDir,
                                   Path reuseRunDir,
                                   RunManifest manifest,
                                   String stageFingerprint) throws Exception {
        Path stageDir = ArtifactPaths.stageDir(context.runDir(), StageName.RETRIEVING.id());
        if (canReuseStageDir(reuseRunDir, StageName.RETRIEVING.id(), stageFingerprint, RetrievalRecord.class)) {
            copyDirectory(ArtifactPaths.stageDir(reuseRunDir, StageName.RETRIEVING.id()), stageDir);
            stageSummary(manifest, StageName.RETRIEVING.id(), 0, 0, true, stageFingerprint);
            return stageDir;
        }
        if (skipExecution(StageName.RETRIEVING, context.runConfig().execution.startFromStage)) {
            if (!Files.exists(stageDir)) {
                throw new IllegalStateException("Retrieving artifact missing for start-from-stage");
            }
            stageSummary(manifest, StageName.RETRIEVING.id(), 0, 0, false, stageFingerprint);
            return stageDir;
        }

        Path indexDir = luceneProjectIndexer.buildIndex(context, "idx-" + stageFingerprint.substring(0, 12));
        prepareStageDirectory(stageDir, context.runConfig().execution.resume);
        StageResumeState state = new StageResumeState(stageDir);
        state.loadOrRebuild(stageDir, RetrievalRecord.class, mapper);

        StageRunStats stats = new StageRunStats();
        try (RotatingJsonlZstdWriter<RetrievalRecord> rawWriter = new RotatingJsonlZstdWriter<>(stageDir, mapper, MAX_RECORDS_PER_PART, MAX_BYTES_PER_PART);
             ResumeAwareWriter<RetrievalRecord> writer = new ResumeAwareWriter<>(rawWriter, state, context.runConfig().execution.resume, stats)) {
            processDirInBatches(maskingDir, MaskingRecord.class, context.runConfig().execution.batchSize,
                    batch -> luceneRetrievalProcessor.process(batch, context, stageFingerprint, indexDir, writer));
        } finally {
            state.close();
        }

        stageSummary(manifest, StageName.RETRIEVING.id(), stats.written.get(), stats.skipped.get(), false, stageFingerprint);
        return stageDir;
    }

    private Path runAugmentationStage(StageContext context,
                                      Path retrievingDir,
                                      Path reuseRunDir,
                                      RunManifest manifest,
                                      String stageFingerprint) throws Exception {
        Path stageDir = ArtifactPaths.stageDir(context.runDir(), StageName.AUGMENTATION.id());
        if (canReuseStageDir(reuseRunDir, StageName.AUGMENTATION.id(), stageFingerprint, AugmentationRecord.class)) {
            copyDirectory(ArtifactPaths.stageDir(reuseRunDir, StageName.AUGMENTATION.id()), stageDir);
            stageSummary(manifest, StageName.AUGMENTATION.id(), 0, 0, true, stageFingerprint);
            return stageDir;
        }
        if (skipExecution(StageName.AUGMENTATION, context.runConfig().execution.startFromStage)) {
            if (!Files.exists(stageDir)) {
                throw new IllegalStateException("Augmentation artifact missing for start-from-stage");
            }
            stageSummary(manifest, StageName.AUGMENTATION.id(), 0, 0, false, stageFingerprint);
            return stageDir;
        }

        prepareStageDirectory(stageDir, context.runConfig().execution.resume);
        StageResumeState state = new StageResumeState(stageDir);
        state.loadOrRebuild(stageDir, AugmentationRecord.class, mapper);

        StageRunStats stats = new StageRunStats();
        try (RotatingJsonlZstdWriter<AugmentationRecord> rawWriter = new RotatingJsonlZstdWriter<>(stageDir, mapper, MAX_RECORDS_PER_PART, MAX_BYTES_PER_PART);
             ResumeAwareWriter<AugmentationRecord> writer = new ResumeAwareWriter<>(rawWriter, state, context.runConfig().execution.resume, stats)) {
            processDirInBatches(retrievingDir, RetrievalRecord.class, context.runConfig().execution.batchSize,
                    batch -> augmentationProcessor.process(batch, context, stageFingerprint, writer));
        } finally {
            state.close();
        }

        stageSummary(manifest, StageName.AUGMENTATION.id(), stats.written.get(), stats.skipped.get(), false, stageFingerprint);
        return stageDir;
    }

    private Path runGenerationStage(StageContext context,
                                    Path augmentationDir,
                                    Path reuseRunDir,
                                    RunManifest manifest,
                                    String stageFingerprint) throws Exception {
        Path stageDir = ArtifactPaths.stageDir(context.runDir(), StageName.GENERATION.id());
        if (canReuseStageDir(reuseRunDir, StageName.GENERATION.id(), stageFingerprint, GenerationRecord.class)) {
            copyDirectory(ArtifactPaths.stageDir(reuseRunDir, StageName.GENERATION.id()), stageDir);
            stageSummary(manifest, StageName.GENERATION.id(), 0, 0, true, stageFingerprint);
            return stageDir;
        }
        if (skipExecution(StageName.GENERATION, context.runConfig().execution.startFromStage)) {
            if (!Files.exists(stageDir)) {
                throw new IllegalStateException("Generation artifact missing for start-from-stage");
            }
            stageSummary(manifest, StageName.GENERATION.id(), 0, 0, false, stageFingerprint);
            return stageDir;
        }

        prepareStageDirectory(stageDir, context.runConfig().execution.resume);
        StageResumeState state = new StageResumeState(stageDir);
        state.loadOrRebuild(stageDir, GenerationRecord.class, mapper);

        StageRunStats stats = new StageRunStats();
        try (RotatingJsonlZstdWriter<GenerationRecord> rawWriter = new RotatingJsonlZstdWriter<>(stageDir, mapper, MAX_RECORDS_PER_PART, MAX_BYTES_PER_PART);
             ResumeAwareWriter<GenerationRecord> writer = new ResumeAwareWriter<>(rawWriter, state, context.runConfig().execution.resume, stats)) {
            processDirInBatches(augmentationDir, AugmentationRecord.class, context.runConfig().execution.batchSize,
                    batch -> generationProcessor.process(batch, context, stageFingerprint, writer));
        } finally {
            state.close();
        }

        stageSummary(manifest, StageName.GENERATION.id(), stats.written.get(), stats.skipped.get(), false, stageFingerprint);
        return stageDir;
    }

    private Path runMetricsStage(StageContext context,
                                 Path generationDir,
                                 Path reuseRunDir,
                                 RunManifest manifest,
                                 String stageFingerprint) throws Exception {
        Path stageDir = ArtifactPaths.stageDir(context.runDir(), StageName.METRICS.id());
        if (canReuseStageDir(reuseRunDir, StageName.METRICS.id(), stageFingerprint, MetricsRecord.class)) {
            copyDirectory(ArtifactPaths.stageDir(reuseRunDir, StageName.METRICS.id()), stageDir);
            stageSummary(manifest, StageName.METRICS.id(), 0, 0, true, stageFingerprint);
            return stageDir;
        }
        if (skipExecution(StageName.METRICS, context.runConfig().execution.startFromStage)) {
            if (!Files.exists(stageDir)) {
                throw new IllegalStateException("Metrics artifact missing for start-from-stage");
            }
            stageSummary(manifest, StageName.METRICS.id(), 0, 0, false, stageFingerprint);
            return stageDir;
        }

        prepareStageDirectory(stageDir, context.runConfig().execution.resume);
        StageResumeState state = new StageResumeState(stageDir);
        state.loadOrRebuild(stageDir, MetricsRecord.class, mapper);

        StageRunStats stats = new StageRunStats();
        try (RotatingJsonlZstdWriter<MetricsRecord> rawWriter = new RotatingJsonlZstdWriter<>(stageDir, mapper, MAX_RECORDS_PER_PART, MAX_BYTES_PER_PART);
             ResumeAwareWriter<MetricsRecord> writer = new ResumeAwareWriter<>(rawWriter, state, context.runConfig().execution.resume, stats)) {
            processDirInBatches(generationDir, GenerationRecord.class, context.runConfig().execution.batchSize,
                    batch -> metricsProcessor.process(batch, context, stageFingerprint, writer));
        } finally {
            state.close();
        }

        stageSummary(manifest, StageName.METRICS.id(), stats.written.get(), stats.skipped.get(), false, stageFingerprint);
        return stageDir;
    }

    private boolean skipExecution(StageName stage, StageName startFrom) {
        return stage.ordinal() < startFrom.ordinal();
    }

    private boolean canReuseDataset(Path reuseRunDir, String expectedFingerprint) {
        if (reuseRunDir == null) {
            return false;
        }
        Path source = ArtifactPaths.datasetRaw(reuseRunDir);
        if (!Files.exists(source)) {
            return false;
        }
        try (JsonlZstdArtifactReader<SampleRecord> reader = new JsonlZstdArtifactReader<>(source, mapper, SampleRecord.class)) {
            return reader.stream().findFirst().map(x -> Objects.equals(x.stageConfigFingerprint(), expectedFingerprint)).orElse(false);
        } catch (Exception e) {
            return false;
        }
    }

    private <T extends StageOutputRecord> boolean canReuseStageDir(Path reuseRunDir,
                                                                   String stageId,
                                                                   String expectedFingerprint,
                                                                   Class<T> type) {
        if (reuseRunDir == null) {
            return false;
        }
        Path sourceDir = ArtifactPaths.stageDir(reuseRunDir, stageId);
        if (!Files.exists(sourceDir)) {
            return false;
        }
        try {
            JsonlZstdDirectoryReader<T> reader = new JsonlZstdDirectoryReader<>(sourceDir, mapper, type);
            try (var stream = reader.stream()) {
                return stream.findFirst()
                        .map(record -> Objects.equals(record.stageHeader().stageConfigFingerprint(), expectedFingerprint))
                        .orElse(false);
            }
        } catch (Exception e) {
            return false;
        }
    }

    private void stageSummary(RunManifest manifest,
                              String stageId,
                              long written,
                              long skipped,
                              boolean reused,
                              String stageFp) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("written", written);
        summary.put("skipped", skipped);
        summary.put("reused", reused);
        summary.put("stage_config_fingerprint", stageFp);
        manifest.stageSummaries().put(stageId, summary);
        manifestStore.write(activeManifestPath, manifest);
    }

    private <T> void processFileInBatches(Path inputFile,
                                          Class<T> type,
                                          int batchSize,
                                          BatchConsumer<T> consumer) throws Exception {
        try (JsonlZstdArtifactReader<T> reader = new JsonlZstdArtifactReader<>(inputFile, mapper, type)) {
            try (var stream = reader.stream()) {
                var iterator = stream.iterator();
                List<T> batch = new ArrayList<>(batchSize);
                while (iterator.hasNext()) {
                    batch.add(iterator.next());
                    if (batch.size() >= batchSize) {
                        consumer.accept(new ArrayList<>(batch));
                        batch.clear();
                    }
                }
                if (!batch.isEmpty()) {
                    consumer.accept(batch);
                }
            }
        }
    }

    private <T> void processDirInBatches(Path inputDir,
                                         Class<T> type,
                                         int batchSize,
                                         BatchConsumer<T> consumer) throws Exception {
        JsonlZstdDirectoryReader<T> reader = new JsonlZstdDirectoryReader<>(inputDir, mapper, type);
        try (var stream = reader.stream()) {
            var iterator = stream.iterator();
            List<T> batch = new ArrayList<>(batchSize);
            while (iterator.hasNext()) {
                batch.add(iterator.next());
                if (batch.size() >= batchSize) {
                    consumer.accept(new ArrayList<>(batch));
                    batch.clear();
                }
            }
            if (!batch.isEmpty()) {
                consumer.accept(batch);
            }
        }
    }

    private void copyDirectory(Path source, Path target) throws IOException {
        if (!Files.exists(source)) {
            return;
        }
        if (Files.exists(target)) {
            deleteDirectory(target);
        }
        try (var stream = Files.walk(source)) {
            stream.sorted(Comparator.naturalOrder())
                    .forEach(path -> {
                        try {
                            Path rel = source.relativize(path);
                            Path dest = target.resolve(rel);
                            if (Files.isDirectory(path)) {
                                Files.createDirectories(dest);
                            } else {
                                Files.createDirectories(dest.getParent());
                                Files.copy(path, dest, StandardCopyOption.REPLACE_EXISTING);
                            }
                        } catch (IOException e) {
                            throw new IllegalStateException("Failed to copy artifacts", e);
                        }
                    });
        }
    }

    private void prepareStageDirectory(Path stageDir, boolean resume) throws IOException {
        if (!resume && Files.exists(stageDir)) {
            deleteDirectory(stageDir);
        }
        Files.createDirectories(stageDir);
    }

    private void deleteDirectory(Path root) throws IOException {
        if (root == null || !Files.exists(root)) {
            return;
        }
        try (var stream = Files.walk(root)) {
            stream.sorted(Comparator.reverseOrder())
                    .forEach(path -> {
                        try {
                            Files.deleteIfExists(path);
                        } catch (IOException e) {
                            throw new IllegalStateException("Failed to clean directory " + root, e);
                        }
                    });
        }
    }

    private String detectBenchmarkCommit() {
        try {
            Process p = new ProcessBuilder("git", "rev-parse", "HEAD")
                    .redirectErrorStream(true)
                    .start();
            String value = new String(p.getInputStream().readAllBytes());
            p.waitFor();
            return value.trim().isBlank() ? "unknown" : value.trim();
        } catch (Exception e) {
            return "unknown";
        }
    }

    private StageFingerprints buildFingerprints(RunConfig config) {
        return new StageFingerprints(
                CanonicalJson.canonicalHash(Map.of("stage", "dataset", "version", "v1", "config", config.dataset)),
                CanonicalJson.canonicalHash(Map.of("stage", "masking", "version", "v1", "config", config.masking)),
                CanonicalJson.canonicalHash(Map.of("stage", "retrieving", "version", "v1", "config", config.retrieval)),
                CanonicalJson.canonicalHash(Map.of("stage", "augmentation", "version", "v1", "config", config.augmentation)),
                CanonicalJson.canonicalHash(Map.of("stage", "generation", "version", "v1", "config", config.generation)),
                CanonicalJson.canonicalHash(Map.of("stage", "metrics", "version", "v1", "config", config.metrics))
        );
    }

    @FunctionalInterface
    private interface BatchConsumer<T> {
        void accept(List<T> batch) throws Exception;
    }

    private record StageFingerprints(
            String datasetFp,
            String maskingFp,
            String retrievalFp,
            String augmentationFp,
            String generationFp,
            String metricsFp
    ) {
    }

    private static final class StageRunStats {
        private final AtomicLong written = new AtomicLong();
        private final AtomicLong skipped = new AtomicLong();
    }

    private static final class ResumeAwareWriter<T extends StageOutputRecord> implements ArtifactWriter<T> {
        private final ArtifactWriter<T> delegate;
        private final StageResumeState state;
        private final boolean resumeEnabled;
        private final StageRunStats stats;

        private ResumeAwareWriter(ArtifactWriter<T> delegate,
                                  StageResumeState state,
                                  boolean resumeEnabled,
                                  StageRunStats stats) {
            this.delegate = delegate;
            this.state = state;
            this.resumeEnabled = resumeEnabled;
            this.stats = stats;
        }

        @Override
        public void write(T value) throws Exception {
            if (resumeEnabled && state.contains(value)) {
                stats.skipped.incrementAndGet();
                return;
            }
            delegate.write(value);
            state.append(value);
            stats.written.incrementAndGet();
        }

        @Override
        public void close() throws Exception {
            delegate.close();
        }
    }
}
