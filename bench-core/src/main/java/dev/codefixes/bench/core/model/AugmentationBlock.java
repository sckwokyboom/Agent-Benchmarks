package dev.codefixes.bench.core.model;

import com.fasterxml.jackson.annotation.JsonProperty;

public record AugmentationBlock(
        @JsonProperty("type") String type,
        @JsonProperty("content_ref") BlobRef contentRef,
        @JsonProperty("priority") int priority
) {
}
