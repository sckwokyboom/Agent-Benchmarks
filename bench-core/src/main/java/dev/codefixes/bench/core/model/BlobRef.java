package dev.codefixes.bench.core.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Objects;

public record BlobRef(String algorithm, String hash) {
    @JsonCreator
    public static BlobRef fromString(String value) {
        if (value == null || !value.contains(":")) {
            throw new IllegalArgumentException("Invalid blob ref: " + value);
        }
        String[] parts = value.split(":", 2);
        return new BlobRef(parts[0], parts[1]);
    }

    public static BlobRef sha256(String hash) {
        return new BlobRef("sha256", hash);
    }

    public BlobRef {
        Objects.requireNonNull(algorithm, "algorithm");
        Objects.requireNonNull(hash, "hash");
    }

    @JsonValue
    public String value() {
        return algorithm + ":" + hash;
    }

    @Override
    public String toString() {
        return value();
    }
}
