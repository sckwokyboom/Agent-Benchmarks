package dev.codefixes.bench.runner;

import dev.codefixes.bench.core.model.StageName;

public record RunnerOptions(
        boolean resume,
        StageName startFromStage,
        String reuseFromRun,
        String runId
) {
    public static RunnerOptions defaults() {
        return new RunnerOptions(false, StageName.DATASET, null, null);
    }
}
