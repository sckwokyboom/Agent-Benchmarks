package dev.codefixes.bench.core.plugin.spi;

import dev.codefixes.bench.core.model.MaskingRecord;
import dev.codefixes.bench.core.model.RetrievalRecord;
import dev.codefixes.bench.core.pipeline.StageContext;

import java.util.List;

public interface Retriever {
    String id();

    List<RetrievalRecord> retrieve(List<MaskingRecord> batch, StageContext context) throws Exception;
}
