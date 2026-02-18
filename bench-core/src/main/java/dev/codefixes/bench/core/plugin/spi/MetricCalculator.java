package dev.codefixes.bench.core.plugin.spi;

import dev.codefixes.bench.core.model.GenerationRecord;
import dev.codefixes.bench.core.model.MetricsRecord;
import dev.codefixes.bench.core.pipeline.StageContext;

import java.util.List;

public interface MetricCalculator {
    String id();

    List<MetricsRecord> calculate(List<GenerationRecord> batch, StageContext context) throws Exception;
}
