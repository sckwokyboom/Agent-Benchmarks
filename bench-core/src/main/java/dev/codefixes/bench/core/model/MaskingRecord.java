package dev.codefixes.bench.core.model;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.LinkedHashMap;
import java.util.Map;

public record MaskingRecord(
        @JsonProperty("sample_id") String sampleId,
        @JsonProperty("stage_config_fingerprint") String stageConfigFingerprint,
        @JsonProperty("input_fingerprint") String inputFingerprint,
        @JsonProperty("project_id") String projectId,
        @JsonProperty("project_fingerprint") ProjectFingerprint projectFingerprint,
        @JsonProperty("file_path") String filePath,
        @JsonProperty("line_span") LineSpan lineSpan,
        @JsonProperty("broken_line_ref") BlobRef brokenLineRef,
        @JsonProperty("masked_context_ref") BlobRef maskedContextRef,
        @JsonProperty("masking_meta") Map<String, Object> maskingMeta,
        @JsonProperty("gold_target_ref") BlobRef goldTargetRef
) implements StageOutputRecord {
    public MaskingRecord {
        if (maskingMeta == null) {
            maskingMeta = new LinkedHashMap<>();
        }
    }

    @Override
    public StageHeader stageHeader() {
        return new StageHeader(sampleId, stageConfigFingerprint, inputFingerprint);
    }
}
