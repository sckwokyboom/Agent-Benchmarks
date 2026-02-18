package dev.codefixes.bench.core.plugin.spi;

public interface CandidateExtractor {
    String id();

    String extractFixedLine(String response);
}
