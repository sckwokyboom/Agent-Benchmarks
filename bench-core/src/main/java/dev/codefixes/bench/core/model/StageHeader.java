package dev.codefixes.bench.core.model;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Objects;

public record StageHeader(
        @JsonProperty("sample_id") String sampleId,
        @JsonProperty("stage_config_fingerprint") String stageConfigFingerprint,
        @JsonProperty("input_fingerprint") String inputFingerprint
) {
    public StageHeader {
        Objects.requireNonNull(sampleId, "sampleId");
        Objects.requireNonNull(stageConfigFingerprint, "stageConfigFingerprint");
        Objects.requireNonNull(inputFingerprint, "inputFingerprint");
    }
}
