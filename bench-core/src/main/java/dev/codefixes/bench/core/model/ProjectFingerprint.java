package dev.codefixes.bench.core.model;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ProjectFingerprint(
        @JsonProperty("commit_sha") String commitSha,
        @JsonProperty("dirty") boolean dirty,
        @JsonProperty("diff_ref") BlobRef diffRef,
        @JsonProperty("content_hash") String contentHash
) {
}
