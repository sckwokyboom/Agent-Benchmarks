package dev.codefixes.bench.core.model;

import com.fasterxml.jackson.annotation.JsonProperty;

public record EnvironmentFingerprint(
        @JsonProperty("java_version") String javaVersion,
        @JsonProperty("javac_version") String javacVersion,
        @JsonProperty("gradle_version") String gradleVersion,
        @JsonProperty("maven_version") String mavenVersion,
        @JsonProperty("os_name") String osName,
        @JsonProperty("os_arch") String osArch,
        @JsonProperty("cpu_count") int cpuCount,
        @JsonProperty("ram_limit_mb") int ramLimitMb,
        @JsonProperty("benchmark_commit") String benchmarkCommit
) {
}
