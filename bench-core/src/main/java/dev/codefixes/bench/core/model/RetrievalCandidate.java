package dev.codefixes.bench.core.model;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.LinkedHashMap;
import java.util.Map;

public record RetrievalCandidate(
        @JsonProperty("doc_id") String docId,
        @JsonProperty("rank") int rank,
        @JsonProperty("score") double score,
        @JsonProperty("text_ref") BlobRef textRef,
        @JsonProperty("metadata") Map<String, Object> metadata
) {
    public RetrievalCandidate {
        if (metadata == null) {
            metadata = new LinkedHashMap<>();
        }
    }
}
