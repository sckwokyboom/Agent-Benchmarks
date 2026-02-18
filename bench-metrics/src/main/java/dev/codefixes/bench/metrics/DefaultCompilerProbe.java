package dev.codefixes.bench.metrics;

import dev.codefixes.bench.core.plugin.spi.CompilerProbe;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

public class DefaultCompilerProbe implements CompilerProbe {
    @Override
    public String id() {
        return "default-compiler-probe";
    }

    @Override
    public CompileResult compile(Path projectDir, String mode, String command, long timeoutSeconds) throws Exception {
        Process process = new ProcessBuilder("sh", "-c", command)
                .directory(projectDir.toFile())
                .redirectErrorStream(true)
                .start();

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        process.getInputStream().transferTo(baos);

        boolean done = process.waitFor(timeoutSeconds, TimeUnit.SECONDS);
        if (!done) {
            process.destroyForcibly();
            return new CompileResult(false, "Timeout after " + timeoutSeconds + "s\n" + baos.toString(StandardCharsets.UTF_8));
        }
        int exit = process.exitValue();
        return new CompileResult(exit == 0, baos.toString(StandardCharsets.UTF_8));
    }
}
