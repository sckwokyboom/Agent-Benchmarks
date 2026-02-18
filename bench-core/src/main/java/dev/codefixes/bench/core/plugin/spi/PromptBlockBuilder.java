package dev.codefixes.bench.core.plugin.spi;

import dev.codefixes.bench.core.model.AugmentationRecord;
import dev.codefixes.bench.core.model.RetrievalRecord;
import dev.codefixes.bench.core.pipeline.StageContext;

import java.util.List;

public interface PromptBlockBuilder {
    String id();

    List<AugmentationRecord> build(List<RetrievalRecord> batch, StageContext context) throws Exception;
}
