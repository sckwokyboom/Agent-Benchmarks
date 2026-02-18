package dev.codefixes.bench.core.plugin.spi;

import java.nio.file.Path;

public interface CompilerProbe {
    String id();

    CompileResult compile(Path projectDir, String mode, String command, long timeoutSeconds) throws Exception;

    record CompileResult(boolean success, String log) {
    }
}
