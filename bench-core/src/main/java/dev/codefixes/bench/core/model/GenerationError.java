package dev.codefixes.bench.core.model;

import com.fasterxml.jackson.annotation.JsonProperty;

public record GenerationError(
        @JsonProperty("message") String message,
        @JsonProperty("type") String type,
        @JsonProperty("retryable") boolean retryable
) {
}
