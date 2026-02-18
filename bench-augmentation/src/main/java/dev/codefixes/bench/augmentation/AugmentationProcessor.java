package dev.codefixes.bench.augmentation;

import dev.codefixes.bench.core.model.AugmentationBlock;
import dev.codefixes.bench.core.model.AugmentationRecord;
import dev.codefixes.bench.core.model.PromptPlan;
import dev.codefixes.bench.core.model.RetrievalCandidate;
import dev.codefixes.bench.core.model.RetrievalRecord;
import dev.codefixes.bench.core.pipeline.StageContext;
import dev.codefixes.bench.core.util.HashUtils;
import dev.codefixes.bench.io.artifact.ArtifactWriter;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class AugmentationProcessor {
    public void process(List<RetrievalRecord> batch,
                        StageContext context,
                        String stageConfigFingerprint,
                        ArtifactWriter<AugmentationRecord> writer) throws Exception {
        for (RetrievalRecord input : batch) {
            List<AugmentationBlock> blocks = new ArrayList<>();

            int priority = 0;
            for (RetrievalCandidate candidate : input.fusedTopk()) {
                blocks.add(new AugmentationBlock("retrieved_code", candidate.textRef(), priority++));
            }

            if (context.runConfig().augmentation.blocks.contains("conventions")) {
                String text = String.join("\n", context.runConfig().augmentation.conventions);
                var conventionsRef = context.blobGateway().put(text.getBytes(StandardCharsets.UTF_8));
                blocks.add(new AugmentationBlock("conventions", conventionsRef, 1000));
            }

            PromptPlan promptPlan = new PromptPlan(
                    context.runConfig().augmentation.maxTokensTotal,
                    context.runConfig().augmentation.truncateStrategy
            );

            String inputFingerprint = HashUtils.sha256Hex(
                    input.sampleId() + "|" + input.retrievalQueryRef() + "|" + input.fusedTopk().size()
            );

            AugmentationRecord output = new AugmentationRecord(
                    input.sampleId(),
                    stageConfigFingerprint,
                    inputFingerprint,
                    input.projectId(),
                    input.projectFingerprint(),
                    input.filePath(),
                    input.lineSpan(),
                    input.brokenLineRef(),
                    input.goldTargetRef(),
                    input.maskedContextRef(),
                    blocks,
                    promptPlan
            );
            writer.write(output);
        }
    }
}
