package dev.codefixes.bench.core.plugin.spi;

import dev.codefixes.bench.core.pipeline.StageContext;

import java.nio.file.Path;

public interface IndexBuilder {
    String id();

    Path buildIndex(StageContext context, String indexId) throws Exception;
}
