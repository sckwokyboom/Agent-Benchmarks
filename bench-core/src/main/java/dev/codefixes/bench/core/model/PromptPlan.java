package dev.codefixes.bench.core.model;

import com.fasterxml.jackson.annotation.JsonProperty;

public record PromptPlan(
        @JsonProperty("max_tokens_total") int maxTokensTotal,
        @JsonProperty("truncate_strategy") String truncateStrategy
) {
}
