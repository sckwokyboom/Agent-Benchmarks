package dev.codefixes.bench.cli.util;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public final class CliPathResolver {
    private CliPathResolver() {
    }

    public static String normalizeUserPath(String raw) {
        if (raw == null) {
            throw new PathResolutionException("Path argument is null", List.of());
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            throw new PathResolutionException("Path argument is empty", List.of());
        }
        return trimmed.replace('\\', '/');
    }

    public static Path resolveConfigPath(String raw) {
        return resolveConfigPath(raw, Path.of("").toAbsolutePath().normalize());
    }

    static Path resolveConfigPath(String raw, Path cwd) {
        String normalized = normalizeUserPath(raw);
        List<Path> candidates = buildCandidates(normalized, cwd);
        for (Path candidate : candidates) {
            if (Files.isRegularFile(candidate)) {
                return candidate.toAbsolutePath().normalize();
            }
        }
        throw new PathResolutionException(
                "Could not locate config file for --config '" + raw + "'. Checked:\n" + renderCandidates(candidates),
                candidates
        );
    }

    public static List<Path> resolveOutputDirCandidates(String raw) {
        return resolveOutputDirCandidates(raw, Path.of("").toAbsolutePath().normalize());
    }

    static List<Path> resolveOutputDirCandidates(String raw, Path cwd) {
        String normalized = normalizeUserPath(raw);
        return buildCandidates(normalized, cwd);
    }

    public static Optional<Path> detectRepoRoot(Path start) {
        if (start == null) {
            return Optional.empty();
        }
        Path current = start.toAbsolutePath().normalize();
        while (current != null) {
            if (Files.exists(current.resolve("settings.gradle"))
                    || Files.exists(current.resolve("settings.gradle.kts"))
                    || Files.exists(current.resolve(".git"))) {
                return Optional.of(current);
            }
            current = current.getParent();
        }
        return Optional.empty();
    }

    private static List<Path> buildCandidates(String normalizedRaw, Path cwd) {
        Path baseCwd = cwd == null ? Path.of("").toAbsolutePath().normalize() : cwd.toAbsolutePath().normalize();
        Path input = Path.of(normalizedRaw);
        Set<Path> dedup = new LinkedHashSet<>();

        if (input.isAbsolute()) {
            dedup.add(input.toAbsolutePath().normalize());
            return new ArrayList<>(dedup);
        }

        dedup.add(baseCwd.resolve(input).normalize().toAbsolutePath());
        detectRepoRoot(baseCwd).ifPresent(root -> dedup.add(root.resolve(input).normalize().toAbsolutePath()));

        return new ArrayList<>(dedup);
    }

    private static String renderCandidates(List<Path> candidates) {
        if (candidates == null || candidates.isEmpty()) {
            return " - <none>";
        }
        StringBuilder sb = new StringBuilder();
        for (Path candidate : candidates) {
            sb.append(" - ").append(candidate.toAbsolutePath().normalize()).append('\n');
        }
        return sb.toString().trim();
    }

    public static final class PathResolutionException extends IllegalArgumentException {
        private final List<Path> candidates;

        public PathResolutionException(String message, List<Path> candidates) {
            super(Objects.requireNonNull(message, "message"));
            this.candidates = candidates == null ? List.of() : List.copyOf(candidates);
        }

        public List<Path> candidates() {
            return candidates;
        }
    }
}
