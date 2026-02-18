package dev.codefixes.bench.core.pipeline;

import dev.codefixes.bench.core.model.StageOutputRecord;

import java.util.List;

public interface Stage<I, O extends StageOutputRecord> {
    String stageId();

    String stageConfigFingerprint();

    void processBatch(List<I> batch, StageContext context, StageOutputWriter<O> writer) throws Exception;
}
