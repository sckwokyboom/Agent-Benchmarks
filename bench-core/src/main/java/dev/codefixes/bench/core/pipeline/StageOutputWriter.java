package dev.codefixes.bench.core.pipeline;

import dev.codefixes.bench.core.model.StageOutputRecord;

public interface StageOutputWriter<T extends StageOutputRecord> {
    void write(T value) throws Exception;
}
