package dev.codefixes.bench.core.util;

import dev.codefixes.bench.core.model.EnvironmentFingerprint;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public final class EnvironmentFingerprintCollector {
    private EnvironmentFingerprintCollector() {
    }

    public static EnvironmentFingerprint collect(int ramLimitMb, String benchmarkCommit) {
        String javaVersion = System.getProperty("java.version");
        String javacVersion = run("javac", "-version");
        String gradleVersion = run("./gradlew", "-v");
        if (gradleVersion == null || gradleVersion.isBlank()) {
            gradleVersion = run("gradle", "-v");
        }
        String mavenVersion = run("mvn", "-v");

        return new EnvironmentFingerprint(
                javaVersion,
                firstLine(javacVersion),
                firstLine(gradleVersion),
                firstLine(mavenVersion),
                System.getProperty("os.name"),
                System.getProperty("os.arch"),
                Runtime.getRuntime().availableProcessors(),
                ramLimitMb,
                benchmarkCommit
        );
    }

    private static String run(String... cmd) {
        try {
            Process process = new ProcessBuilder(cmd)
                    .redirectErrorStream(true)
                    .start();
            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    sb.append(line).append('\n');
                }
            }
            int code = process.waitFor();
            if (code != 0) {
                return null;
            }
            return sb.toString().trim();
        } catch (Exception e) {
            return null;
        }
    }

    private static String firstLine(String text) {
        if (text == null || text.isBlank()) {
            return "unknown";
        }
        int idx = text.indexOf('\n');
        return idx < 0 ? text : text.substring(0, idx);
    }
}
