package dev.codefixes.bench.core.model;

import com.fasterxml.jackson.annotation.JsonProperty;

public record MetricsValue(
        @JsonProperty("exact_match") boolean exactMatch,
        @JsonProperty("edit_similarity") double editSimilarity,
        @JsonProperty("compiles") boolean compiles,
        @JsonProperty("compile_log_ref") BlobRef compileLogRef,
        @JsonProperty("tests_pass") Boolean testsPass,
        @JsonProperty("test_log_ref") BlobRef testLogRef
) {
}
