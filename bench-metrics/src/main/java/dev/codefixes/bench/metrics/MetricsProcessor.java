package dev.codefixes.bench.metrics;

import dev.codefixes.bench.core.model.Aggregates;
import dev.codefixes.bench.core.model.BlobRef;
import dev.codefixes.bench.core.model.GenerationCandidate;
import dev.codefixes.bench.core.model.GenerationRecord;
import dev.codefixes.bench.core.model.MetricsRecord;
import dev.codefixes.bench.core.model.MetricsValue;
import dev.codefixes.bench.core.pipeline.StageContext;
import dev.codefixes.bench.core.plugin.spi.CompilerProbe;
import dev.codefixes.bench.core.util.HashUtils;
import dev.codefixes.bench.io.artifact.ArtifactWriter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;

public class MetricsProcessor {
    private final CompilerProbe compilerProbe;

    public MetricsProcessor(CompilerProbe compilerProbe) {
        this.compilerProbe = compilerProbe;
    }

    public void process(List<GenerationRecord> batch,
                        StageContext context,
                        String stageConfigFingerprint,
                        ArtifactWriter<MetricsRecord> writer) throws Exception {
        TextNormalizer normalizer = new TextNormalizer(context.runConfig().metrics.normalization);

        for (GenerationRecord input : batch) {
            String gold = new String(context.blobGateway().get(input.goldTargetRef()), StandardCharsets.UTF_8);
            String normalizedGold = normalizer.normalizeLine(gold);

            boolean anyExact = false;
            List<MetricsRecord> localRecords = new ArrayList<>();

            for (GenerationCandidate candidate : input.candidates()) {
                String fixed = new String(context.blobGateway().get(candidate.extractedFixedLineRef()), StandardCharsets.UTF_8);
                String normalizedFixed = normalizer.normalizeLine(fixed);

                boolean exact = normalizedGold.equals(normalizedFixed);
                anyExact = anyExact || exact;
                double similarity = EditDistance.normalizedSimilarity(normalizedGold, normalizedFixed);

                CompilerProbe.CompileResult compile = compileCandidate(context, input.filePath(), input.lineSpan().startLine(), input.lineSpan().endLine(), fixed);
                BlobRef compileLogRef = context.blobGateway().put(compile.log().getBytes(StandardCharsets.UTF_8));

                MetricsValue metrics = new MetricsValue(
                        exact,
                        similarity,
                        compile.success(),
                        compileLogRef,
                        null,
                        null
                );
                Aggregates aggregates = new Aggregates(null, null);

                String inputFingerprint = HashUtils.sha256Hex(input.sampleId() + "|" + candidate.candidateId() + "|" + candidate.extractedFixedLineRef());
                localRecords.add(new MetricsRecord(
                        input.sampleId(),
                        stageConfigFingerprint,
                        inputFingerprint,
                        candidate.candidateId(),
                        metrics,
                        aggregates
                ));
            }

            double passAtK = anyExact ? 1.0 : 0.0;
            for (MetricsRecord record : localRecords) {
                writer.write(new MetricsRecord(
                        record.sampleId(),
                        record.stageConfigFingerprint(),
                        record.inputFingerprint(),
                        record.candidateId(),
                        record.metrics(),
                        new Aggregates(passAtK, anyExact)
                ));
            }

            if (localRecords.isEmpty()) {
                String inputFingerprint = HashUtils.sha256Hex(input.sampleId() + "|empty");
                writer.write(new MetricsRecord(
                        input.sampleId(),
                        stageConfigFingerprint,
                        inputFingerprint,
                        "none",
                        new MetricsValue(false, 0.0, false, null, null, null),
                        new Aggregates(0.0, false)
                ));
            }
        }
    }

    private CompilerProbe.CompileResult compileCandidate(StageContext context,
                                                         String filePath,
                                                         int startLine,
                                                         int endLine,
                                                         String candidateLine) throws Exception {
        Path temp = Files.createTempDirectory("codefixes-compile-");
        try {
            copyDirectory(context.projectPath(), temp);
            Path targetFile = temp.resolve(filePath);
            if (Files.exists(targetFile)) {
                List<String> lines = Files.readAllLines(targetFile, StandardCharsets.UTF_8);
                if (startLine >= 1 && endLine <= lines.size() && startLine <= endLine) {
                    List<String> replaced = new ArrayList<>();
                    replaced.addAll(lines.subList(0, startLine - 1));
                    replaced.add(candidateLine);
                    replaced.addAll(lines.subList(endLine, lines.size()));
                    Files.write(targetFile, replaced, StandardCharsets.UTF_8);
                }
            }

            String mode = context.runConfig().metrics.compile.mode.toLowerCase();
            String command;
            switch (mode) {
                case "file" -> {
                    String configured = context.runConfig().metrics.compile.commandFile;
                    if (configured == null || configured.isBlank() || configured.equals("javac")) {
                        command = "javac " + filePath;
                    } else {
                        command = configured;
                    }
                }
                case "module" -> command = context.runConfig().metrics.compile.commandModule;
                case "project" -> command = context.runConfig().metrics.compile.commandProject;
                default -> command = context.runConfig().metrics.compile.commandProject;
            }

            return compilerProbe.compile(temp, mode, command, context.runConfig().metrics.compile.timeoutSeconds);
        } finally {
            deleteRecursively(temp);
        }
    }

    private static void copyDirectory(Path source, Path destination) throws IOException {
        Files.walkFileTree(source, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                String name = dir.getFileName() != null ? dir.getFileName().toString() : "";
                if (name.equals(".git") || name.equals("build") || name.equals(".gradle") || name.equals("target") || name.equals("out") || name.equals("runs")) {
                    return FileVisitResult.SKIP_SUBTREE;
                }
                Files.createDirectories(destination.resolve(source.relativize(dir)));
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                Path target = destination.resolve(source.relativize(file));
                Files.copy(file, target);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    private static void deleteRecursively(Path root) throws IOException {
        if (root == null || !Files.exists(root)) {
            return;
        }
        Files.walkFileTree(root, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                Files.deleteIfExists(file);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult postVisitDirectory(Path dir, IOException exc) throws IOException {
                Files.deleteIfExists(dir);
                return FileVisitResult.CONTINUE;
            }
        });
    }
}
