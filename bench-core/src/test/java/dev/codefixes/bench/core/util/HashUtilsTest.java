package dev.codefixes.bench.core.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class HashUtilsTest {
    @Test
    void sha256HexIsDeterministic() {
        String hash1 = HashUtils.sha256Hex("abc");
        String hash2 = HashUtils.sha256Hex("abc");
        String hash3 = HashUtils.sha256Hex("abcd");

        assertThat(hash1).isEqualTo(hash2);
        assertThat(hash1).hasSize(64);
        assertThat(hash3).isNotEqualTo(hash1);
    }
}
