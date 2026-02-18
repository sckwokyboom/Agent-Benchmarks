package dev.codefixes.bench.metrics;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class EditDistanceTest {
    @Test
    void normalizedSimilarityWorks() {
        assertThat(EditDistance.normalizedSimilarity("abc", "abc")).isEqualTo(1.0);
        assertThat(EditDistance.normalizedSimilarity("abc", "xyz")).isLessThan(0.5);
    }
}
