package dev.codefixes.bench.core.config;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonAlias;
import dev.codefixes.bench.core.model.BreakType;
import dev.codefixes.bench.core.model.StageName;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = false)
public class RunConfig {
    @Valid
    @NotNull
    public DatasetConfig dataset = new DatasetConfig();

    @Valid
    @NotNull
    public MaskingConfig masking = new MaskingConfig();

    @Valid
    @NotNull
    public RetrievalConfig retrieval = new RetrievalConfig();

    @Valid
    @NotNull
    public AugmentationConfig augmentation = new AugmentationConfig();

    @Valid
    @NotNull
    public GenerationConfig generation = new GenerationConfig();

    @Valid
    @NotNull
    public MetricsConfig metrics = new MetricsConfig();

    @Valid
    @NotNull
    public ExecutionConfig execution = new ExecutionConfig();

    public void validateInvariants() {
        if (!retrieval.leakagePrevention.enabled) {
            throw new IllegalArgumentException("retrieval.leakage_prevention.enabled must be true");
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = false)
    public static class DatasetConfig {
        @NotBlank
        @JsonProperty("project_path")
        public String projectPath;

        @JsonProperty("project_id")
        public String projectId = "default-project";

        @JsonProperty("break_types")
        public Map<BreakType, Double> breakTypeProbabilities = defaultBreaks();

        @JsonProperty("add_arg_expressions")
        public List<String> addArgExpressions = new ArrayList<>(List.of("null", "0", "\"\""));

        @Valid
        public DatasetFilters filters = new DatasetFilters();

        @JsonProperty("context_window_lines")
        @Min(1)
        public int contextWindowLines = 24;

        @JsonProperty("quick_parse_validation")
        public boolean quickParseValidation = true;

        private static Map<BreakType, Double> defaultBreaks() {
            Map<BreakType, Double> map = new EnumMap<>(BreakType.class);
            map.put(BreakType.SWAP_ARGS, 0.5);
            map.put(BreakType.DROP_ARG, 0.3);
            map.put(BreakType.ADD_ARG, 0.2);
            return map;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = false)
    public static class DatasetFilters {
        @JsonProperty("min_line_length")
        @Min(1)
        public int minLineLength = 4;

        @JsonProperty("max_line_length")
        @Min(8)
        public int maxLineLength = 400;

        @JsonProperty("max_context_chars")
        @Min(64)
        public int maxContextChars = 10000;

        @JsonProperty("file_extensions")
        public List<String> fileExtensions = new ArrayList<>(List.of(".java"));

        @JsonProperty("sample_limit")
        @Min(1)
        public int sampleLimit = 10000;
    }

    @JsonIgnoreProperties(ignoreUnknown = false)
    public static class MaskingConfig {
        public String strategy = "DELETE_LINE_SPAN";

        @JsonProperty("context_window")
        @Min(1)
        public int contextWindow = 24;
    }

    @JsonIgnoreProperties(ignoreUnknown = false)
    public static class RetrievalConfig {
        @JsonProperty("index_unit")
        public String indexUnit = "method";

        public List<String> retrievers = new ArrayList<>(List.of("lucene-bm25"));

        @JsonProperty("top_k")
        @Min(1)
        public int topK = 5;

        @Valid
        @JsonProperty("leakage_prevention")
        @JsonAlias("leakagePrevention")
        public LeakagePrevention leakagePrevention = new LeakagePrevention();

        @JsonProperty("chunk_lines")
        @Min(5)
        public int chunkLines = 40;
    }

    @JsonIgnoreProperties(ignoreUnknown = false)
    public static class LeakagePrevention {
        public boolean enabled = true;
    }

    @JsonIgnoreProperties(ignoreUnknown = false)
    public static class AugmentationConfig {
        public List<String> blocks = new ArrayList<>(List.of("retrieved_code", "conventions"));

        @JsonProperty("max_tokens_total")
        @Min(64)
        public int maxTokensTotal = 4096;

        @JsonProperty("truncate_strategy")
        public String truncateStrategy = "drop-low-priority";

        public List<String> conventions = new ArrayList<>(List.of("Return only a single fixed Java line."));
    }

    @JsonIgnoreProperties(ignoreUnknown = false)
    public static class GenerationConfig {
        public String endpoint = "http://localhost:8000";

        public String model = "local-model";

        @JsonProperty("decoding_params")
        public Map<String, Object> decodingParams = defaultDecodingParams();

        @JsonProperty("generation_concurrency")
        @Min(1)
        public int generationConcurrency = 4;

        @JsonProperty("timeout_seconds")
        @Min(1)
        public int timeoutSeconds = 60;

        @Min(0)
        public int retries = 2;

        @JsonProperty("retry_backoff_ms")
        @Min(0)
        public int retryBackoffMs = 800;

        @Valid
        @JsonProperty("extraction_rules")
        public ExtractionRules extractionRules = new ExtractionRules();

        private static Map<String, Object> defaultDecodingParams() {
            Map<String, Object> params = new LinkedHashMap<>();
            params.put("temperature", 0.0);
            params.put("top_p", 1.0);
            params.put("n", 1);
            return params;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = false)
    public static class ExtractionRules {
        @JsonProperty("prefer_java_code_block")
        public boolean preferJavaCodeBlock = true;

        @JsonProperty("fallback_regex")
        public String fallbackRegex = "^([^\\r\\n]+)";

        @JsonProperty("fallback_first_line")
        public boolean fallbackFirstLine = true;
    }

    @JsonIgnoreProperties(ignoreUnknown = false)
    public static class MetricsConfig {
        public List<String> metrics = new ArrayList<>(List.of("exact_match", "edit_similarity", "compilability"));

        @Valid
        public Normalization normalization = new Normalization();

        @Valid
        public Compile compile = new Compile();

        @Valid
        public Tests tests = new Tests();
    }

    @JsonIgnoreProperties(ignoreUnknown = false)
    public static class Normalization {
        @JsonProperty("aggressive_trim")
        public boolean aggressiveTrim = true;

        @JsonProperty("normalize_whitespace")
        public boolean normalizeWhitespace = true;

        @JsonProperty("google_java_format")
        public boolean googleJavaFormat = true;
    }

    @JsonIgnoreProperties(ignoreUnknown = false)
    public static class Compile {
        public String mode = "project";

        @JsonProperty("command_file")
        public String commandFile = "javac";

        @JsonProperty("command_module")
        public String commandModule = "./gradlew :compileJava --no-daemon";

        @JsonProperty("command_project")
        public String commandProject = "./gradlew compileJava --no-daemon";

        @JsonProperty("timeout_seconds")
        @Min(1)
        public int timeoutSeconds = 120;

        @JsonProperty("isolation")
        public String isolation = "per_batch";
    }

    @JsonIgnoreProperties(ignoreUnknown = false)
    public static class Tests {
        public boolean enabled = false;

        @JsonProperty("gradle_command")
        public String gradleCommand = "./gradlew test --no-daemon";

        @JsonProperty("maven_command")
        public String mavenCommand = "mvn test";

        @JsonProperty("timeout_seconds")
        @Min(1)
        public int timeoutSeconds = 300;
    }

    @JsonIgnoreProperties(ignoreUnknown = false)
    public static class ExecutionConfig {
        @JsonProperty("batch_size")
        @Min(1)
        public int batchSize = 64;

        @JsonProperty("retrieval_workers")
        @Min(1)
        public int retrievalWorkers = 4;

        @JsonProperty("metrics_workers")
        @Min(1)
        public int metricsWorkers = 2;

        @JsonProperty("output_dir")
        public String outputDir = "runs";

        public boolean shuffle = true;

        @JsonProperty("shuffle_seed")
        public long shuffleSeed = 42L;

        @JsonProperty("shuffle_buckets")
        @Min(2)
        public int shuffleBuckets = 64;

        @JsonProperty("resume")
        public boolean resume = false;

        @JsonProperty("start_from_stage")
        public StageName startFromStage = StageName.DATASET;

        @JsonProperty("reuse_from_run")
        public String reuseFromRun;

        @JsonProperty("ram_limit_mb")
        @Min(256)
        public int ramLimitMb = 4096;

        public Path outputPath() {
            return Path.of(outputDir);
        }
    }
}
