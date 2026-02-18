package dev.codefixes.bench.core.model;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

public record RunManifest(
        @JsonProperty("run_id") String runId,
        @JsonProperty("run_fingerprint") String runFingerprint,
        @JsonProperty("project_fingerprint") ProjectFingerprint projectFingerprint,
        @JsonProperty("environment_fingerprint") EnvironmentFingerprint environmentFingerprint,
        @JsonProperty("created_at") Instant createdAt,
        @JsonProperty("stage_summaries") Map<String, Map<String, Object>> stageSummaries
) {
    public RunManifest {
        if (stageSummaries == null) {
            stageSummaries = new LinkedHashMap<>();
        }
    }
}
