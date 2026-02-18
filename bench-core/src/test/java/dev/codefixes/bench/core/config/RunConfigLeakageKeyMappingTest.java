package dev.codefixes.bench.core.config;

import dev.codefixes.bench.core.util.ConfigIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RunConfigLeakageKeyMappingTest {
    @TempDir
    Path tempDir;

    @Test
    void acceptsSnakeCaseLeakageKey() throws Exception {
        Path cfg = tempDir.resolve("snake.yaml");
        Files.writeString(cfg, """
                dataset:
                  project_path: "/tmp/project"
                retrieval:
                  leakage_prevention:
                    enabled: true
                """);

        RunConfig config = ConfigIO.load(cfg);
        assertThat(config.retrieval.leakagePrevention.enabled).isTrue();
    }

    @Test
    void acceptsCamelCaseLeakageKey() throws Exception {
        Path cfg = tempDir.resolve("camel.yaml");
        Files.writeString(cfg, """
                dataset:
                  project_path: "/tmp/project"
                retrieval:
                  leakagePrevention:
                    enabled: true
                """);

        RunConfig config = ConfigIO.load(cfg);
        assertThat(config.retrieval.leakagePrevention.enabled).isTrue();
    }

    @Test
    void invariantStillAppliesForBothKeyStyles() throws Exception {
        Path cfg = tempDir.resolve("invalid.yaml");
        Files.writeString(cfg, """
                dataset:
                  project_path: "/tmp/project"
                retrieval:
                  leakagePrevention:
                    enabled: false
                """);

        assertThatThrownBy(() -> ConfigIO.load(cfg))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("leakage_prevention.enabled must be true");
    }
}
