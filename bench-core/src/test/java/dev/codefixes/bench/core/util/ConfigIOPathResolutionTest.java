package dev.codefixes.bench.core.util;

import dev.codefixes.bench.core.config.RunConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class ConfigIOPathResolutionTest {
    @TempDir
    Path tempDir;

    @Test
    void resolvesRelativeProjectAndOutputPathsFromConfigDirectory() throws Exception {
        Path repoRoot = tempDir.resolve("repo");
        Path examplesDir = repoRoot.resolve("examples");
        Files.createDirectories(examplesDir);

        Path configPath = examplesDir.resolve("run.yaml");
        Files.writeString(configPath, """
                dataset:
                  project_path: "./fixed-project"
                retrieval:
                  leakage_prevention:
                    enabled: true
                execution:
                  output_dir: "../runs"
                """);

        RunConfig config = ConfigIO.load(configPath);

        assertThat(Path.of(config.dataset.projectPath).toAbsolutePath().normalize())
                .isEqualTo(examplesDir.resolve("fixed-project").toAbsolutePath().normalize());
        assertThat(Path.of(config.execution.outputDir).toAbsolutePath().normalize())
                .isEqualTo(repoRoot.resolve("runs").toAbsolutePath().normalize());
    }
}
