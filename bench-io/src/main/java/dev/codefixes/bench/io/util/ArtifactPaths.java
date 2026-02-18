package dev.codefixes.bench.io.util;

import java.nio.file.Path;

public final class ArtifactPaths {
    private ArtifactPaths() {
    }

    public static Path runDir(Path outputDir, String runId) {
        return outputDir.resolve(runId);
    }

    public static Path stageDir(Path runDir, String stageId) {
        return runDir.resolve(stageId);
    }

    public static Path datasetRaw(Path runDir) {
        return runDir.resolve("dataset").resolve("raw_samples.jsonl.zst");
    }

    public static Path manifest(Path runDir) {
        return runDir.resolve("run_manifest.json");
    }

    public static Path config(Path runDir) {
        return runDir.resolve("run_config.yaml");
    }

    public static Path blobs(Path runDir) {
        return runDir.resolve("blobs");
    }

    public static Path indices(Path runDir) {
        return runDir.resolve("indices");
    }
}
