package dev.codefixes.bench.core.model;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.ArrayList;
import java.util.List;

public record RetrievalRecord(
        @JsonProperty("sample_id") String sampleId,
        @JsonProperty("stage_config_fingerprint") String stageConfigFingerprint,
        @JsonProperty("input_fingerprint") String inputFingerprint,
        @JsonProperty("project_id") String projectId,
        @JsonProperty("project_fingerprint") ProjectFingerprint projectFingerprint,
        @JsonProperty("file_path") String filePath,
        @JsonProperty("line_span") LineSpan lineSpan,
        @JsonProperty("broken_line_ref") BlobRef brokenLineRef,
        @JsonProperty("gold_target_ref") BlobRef goldTargetRef,
        @JsonProperty("masked_context_ref") BlobRef maskedContextRef,
        @JsonProperty("retrieval_query_ref") BlobRef retrievalQueryRef,
        @JsonProperty("retrievals") List<RetrievalCandidate> retrievals,
        @JsonProperty("fused_topk") List<RetrievalCandidate> fusedTopk,
        @JsonProperty("leakage_detected") boolean leakageDetected,
        @JsonProperty("leakage_filtered_count") int leakageFilteredCount
) implements StageOutputRecord {
    public RetrievalRecord {
        if (retrievals == null) {
            retrievals = new ArrayList<>();
        }
        if (fusedTopk == null) {
            fusedTopk = new ArrayList<>();
        }
    }

    @Override
    public StageHeader stageHeader() {
        return new StageHeader(sampleId, stageConfigFingerprint, inputFingerprint);
    }
}
