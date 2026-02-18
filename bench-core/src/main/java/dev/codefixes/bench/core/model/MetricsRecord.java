package dev.codefixes.bench.core.model;

import com.fasterxml.jackson.annotation.JsonProperty;

public record MetricsRecord(
        @JsonProperty("sample_id") String sampleId,
        @JsonProperty("stage_config_fingerprint") String stageConfigFingerprint,
        @JsonProperty("input_fingerprint") String inputFingerprint,
        @JsonProperty("candidate_id") String candidateId,
        @JsonProperty("metrics") MetricsValue metrics,
        @JsonProperty("aggregates") Aggregates aggregates
) implements StageOutputRecord {
    @Override
    public StageHeader stageHeader() {
        return new StageHeader(sampleId, stageConfigFingerprint, inputFingerprint);
    }
}
