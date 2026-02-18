package dev.codefixes.bench.dataset;

import dev.codefixes.bench.core.model.BlobRef;
import dev.codefixes.bench.core.model.MaskingRecord;
import dev.codefixes.bench.core.model.SampleRecord;
import dev.codefixes.bench.core.util.HashUtils;
import dev.codefixes.bench.io.artifact.ArtifactWriter;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class MaskingStageProcessor {
    public void process(List<SampleRecord> batch,
                        String stageConfigFingerprint,
                        dev.codefixes.bench.core.pipeline.StageContext context,
                        ArtifactWriter<MaskingRecord> writer) throws Exception {
        for (SampleRecord sample : batch) {
            String prefix = new String(context.blobGateway().get(sample.contextPrefixRef()), StandardCharsets.UTF_8);
            String suffix = new String(context.blobGateway().get(sample.contextSuffixRef()), StandardCharsets.UTF_8);
            String masked = prefix.isBlank() ? suffix : (suffix.isBlank() ? prefix : prefix + "\n" + suffix);
            BlobRef maskedRef = context.blobGateway().put(masked.getBytes(StandardCharsets.UTF_8));

            Map<String, Object> maskingMeta = new LinkedHashMap<>();
            maskingMeta.put("strategy", "DELETE_LINE_SPAN");
            maskingMeta.put("removed_start", sample.lineSpan().startLine());
            maskingMeta.put("removed_end", sample.lineSpan().endLine());

            String inputFingerprint = HashUtils.sha256Hex(sample.sampleId() + "|" + sample.contextWindowRef() + "|" + sample.originalLineRef());
            MaskingRecord record = new MaskingRecord(
                    sample.sampleId(),
                    stageConfigFingerprint,
                    inputFingerprint,
                    sample.projectId(),
                    sample.projectFingerprint(),
                    sample.filePath(),
                    sample.lineSpan(),
                    sample.brokenLineRef(),
                    maskedRef,
                    maskingMeta,
                    sample.originalLineRef()
            );
            writer.write(record);
        }
    }
}
