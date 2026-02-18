package dev.codefixes.bench.cli.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CliPathResolverTest {
    @TempDir
    Path tempDir;

    @Test
    void resolvesBackslashConfigPathWithRepoFallback() throws Exception {
        Path repoRoot = tempDir.resolve("repo");
        Path benchCliDir = repoRoot.resolve("bench-cli");
        Path config = repoRoot.resolve("examples").resolve("run_config.fixed.no_llm.yaml");

        Files.createDirectories(benchCliDir);
        Files.createDirectories(config.getParent());
        Files.writeString(repoRoot.resolve("settings.gradle"), "rootProject.name='x'\n");
        Files.writeString(config, "dataset:\n  project_path: './fixed-project'\n");

        Path resolved = CliPathResolver.resolveConfigPath("examples\\run_config.fixed.no_llm.yaml", benchCliDir);
        assertThat(resolved).isEqualTo(config.toAbsolutePath().normalize());
    }

    @Test
    void reportsCheckedCandidatesWhenConfigMissing() throws Exception {
        Path repoRoot = tempDir.resolve("repo");
        Path benchCliDir = repoRoot.resolve("bench-cli");
        Files.createDirectories(benchCliDir);
        Files.writeString(repoRoot.resolve("settings.gradle"), "rootProject.name='x'\n");

        assertThatThrownBy(() -> CliPathResolver.resolveConfigPath("examples/missing.yaml", benchCliDir))
                .isInstanceOf(CliPathResolver.PathResolutionException.class)
                .hasMessageContaining("Checked:")
                .hasMessageContaining("examples/missing.yaml");
    }

    @Test
    void outputDirCandidatesIncludeCwdAndRepoRoot() throws Exception {
        Path repoRoot = tempDir.resolve("repo");
        Path benchCliDir = repoRoot.resolve("bench-cli");
        Files.createDirectories(benchCliDir);
        Files.writeString(repoRoot.resolve("settings.gradle"), "rootProject.name='x'\n");

        List<Path> candidates = CliPathResolver.resolveOutputDirCandidates("runs", benchCliDir);
        assertThat(candidates).contains(benchCliDir.resolve("runs").toAbsolutePath().normalize());
        assertThat(candidates).contains(repoRoot.resolve("runs").toAbsolutePath().normalize());
    }
}
