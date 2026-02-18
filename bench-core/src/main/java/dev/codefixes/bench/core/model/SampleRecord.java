package dev.codefixes.bench.core.model;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.LinkedHashMap;
import java.util.Map;

public record SampleRecord(
        @JsonProperty("sample_id") String sampleId,
        @JsonProperty("stage_config_fingerprint") String stageConfigFingerprint,
        @JsonProperty("input_fingerprint") String inputFingerprint,
        @JsonProperty("project_id") String projectId,
        @JsonProperty("project_fingerprint") ProjectFingerprint projectFingerprint,
        @JsonProperty("file_path") String filePath,
        @JsonProperty("line_span") LineSpan lineSpan,
        @JsonProperty("original_line") BlobRef originalLineRef,
        @JsonProperty("broken_line") BlobRef brokenLineRef,
        @JsonProperty("context_prefix") BlobRef contextPrefixRef,
        @JsonProperty("context_suffix") BlobRef contextSuffixRef,
        @JsonProperty("context_window") BlobRef contextWindowRef,
        @JsonProperty("break_type") BreakType breakType,
        @JsonProperty("break_params") Map<String, Object> breakParams
) implements StageOutputRecord {
    public SampleRecord {
        if (breakParams == null) {
            breakParams = new LinkedHashMap<>();
        }
    }

    @Override
    public StageHeader stageHeader() {
        return new StageHeader(sampleId, stageConfigFingerprint, inputFingerprint);
    }
}
