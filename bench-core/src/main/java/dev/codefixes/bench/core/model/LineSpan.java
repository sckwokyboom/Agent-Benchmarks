package dev.codefixes.bench.core.model;

import java.util.Objects;

public record LineSpan(int startLine, int endLine) {
    public LineSpan {
        if (startLine <= 0 || endLine <= 0) {
            throw new IllegalArgumentException("Lines must be positive");
        }
        if (endLine < startLine) {
            throw new IllegalArgumentException("endLine < startLine");
        }
    }

    public boolean overlaps(LineSpan other) {
        Objects.requireNonNull(other, "other");
        return !(endLine < other.startLine() || startLine > other.endLine());
    }
}
