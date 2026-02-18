package dev.codefixes.bench.core.model;

public enum StageName {
    DATASET,
    MASKING,
    RETRIEVING,
    AUGMENTATION,
    GENERATION,
    METRICS;

    public String id() {
        return name().toLowerCase();
    }
}
