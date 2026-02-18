package dev.codefixes.bench.core.pipeline;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.codefixes.bench.core.config.RunConfig;
import dev.codefixes.bench.core.model.BlobRef;
import dev.codefixes.bench.core.model.ProjectFingerprint;
import dev.codefixes.bench.core.plugin.PluginRegistry;

import java.io.IOException;
import java.nio.file.Path;

public record StageContext(
        String runId,
        Path runDir,
        Path projectPath,
        RunConfig runConfig,
        ProjectFingerprint projectFingerprint,
        BlobGateway blobGateway,
        ObjectMapper objectMapper,
        PluginRegistry pluginRegistry
) {
    public interface BlobGateway {
        BlobRef put(byte[] bytes) throws IOException;

        byte[] get(BlobRef ref) throws IOException;

        boolean exists(BlobRef ref);
    }
}
