package dev.codefixes.bench.core.model;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.LinkedHashMap;
import java.util.Map;

public record GenerationCandidate(
        @JsonProperty("candidate_id") String candidateId,
        @JsonProperty("raw_text_ref") BlobRef rawTextRef,
        @JsonProperty("extracted_fixed_line_ref") BlobRef extractedFixedLineRef,
        @JsonProperty("finish_reason") String finishReason,
        @JsonProperty("usage") Map<String, Object> usage,
        @JsonProperty("latency_ms") long latencyMs
) {
    public GenerationCandidate {
        if (usage == null) {
            usage = new LinkedHashMap<>();
        }
    }
}
