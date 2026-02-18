package dev.codefixes.bench.core.model;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.ArrayList;
import java.util.List;

public record GenerationRecord(
        @JsonProperty("sample_id") String sampleId,
        @JsonProperty("stage_config_fingerprint") String stageConfigFingerprint,
        @JsonProperty("input_fingerprint") String inputFingerprint,
        @JsonProperty("project_id") String projectId,
        @JsonProperty("project_fingerprint") ProjectFingerprint projectFingerprint,
        @JsonProperty("file_path") String filePath,
        @JsonProperty("line_span") LineSpan lineSpan,
        @JsonProperty("gold_target_ref") BlobRef goldTargetRef,
        @JsonProperty("model_endpoint") String modelEndpoint,
        @JsonProperty("model_name") String modelName,
        @JsonProperty("request_messages_ref") BlobRef requestMessagesRef,
        @JsonProperty("decoding_params") java.util.Map<String, Object> decodingParams,
        @JsonProperty("candidates") List<GenerationCandidate> candidates,
        @JsonProperty("errors") List<GenerationError> errors
) implements StageOutputRecord {
    public GenerationRecord {
        if (decodingParams == null) {
            decodingParams = new java.util.LinkedHashMap<>();
        }
        if (candidates == null) {
            candidates = new ArrayList<>();
        }
        if (errors == null) {
            errors = new ArrayList<>();
        }
    }

    @Override
    public StageHeader stageHeader() {
        return new StageHeader(sampleId, stageConfigFingerprint, inputFingerprint);
    }
}
