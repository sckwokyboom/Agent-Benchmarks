package dev.codefixes.bench.core.model;

import com.fasterxml.jackson.annotation.JsonProperty;

public record Aggregates(
        @JsonProperty("pass_at_k") Double passAtK,
        @JsonProperty("best_of_k") Boolean bestOfK
) {
}
