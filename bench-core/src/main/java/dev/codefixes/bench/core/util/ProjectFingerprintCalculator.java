package dev.codefixes.bench.core.util;

import dev.codefixes.bench.core.model.BlobRef;
import dev.codefixes.bench.core.model.ProjectFingerprint;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class ProjectFingerprintCalculator {
    public interface DiffSink {
        BlobRef persist(byte[] diffBytes) throws IOException;
    }

    private static final List<String> EXCLUDED_DIRS = List.of(".git", "build", ".gradle", "target", "out", ".idea", "__pycache__", ".cache", "runs");

    private ProjectFingerprintCalculator() {
    }

    public static ProjectFingerprint calculate(Path projectPath, DiffSink diffSink) {
        String commitSha = null;
        boolean dirty = false;
        BlobRef diffRef = null;

        if (Files.exists(projectPath.resolve(".git"))) {
            commitSha = runAndTrim(projectPath, "git", "rev-parse", "HEAD");
            String status = runAndTrim(projectPath, "git", "status", "--porcelain");
            dirty = status != null && !status.isBlank();
            if (dirty && diffSink != null) {
                String diff = runAndTrim(projectPath, "git", "diff", "--binary", "HEAD");
                if (diff != null && !diff.isBlank()) {
                    try {
                        diffRef = diffSink.persist(diff.getBytes(StandardCharsets.UTF_8));
                    } catch (IOException e) {
                        throw new IllegalStateException("Failed to persist git diff", e);
                    }
                }
            }
        }

        String contentHash = computeContentHash(projectPath);
        return new ProjectFingerprint(commitSha, dirty, diffRef, contentHash);
    }

    public static String computeContentHash(Path root) {
        List<String> fileHashes = new ArrayList<>();
        try {
            Files.walkFileTree(root, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                    String name = dir.getFileName() != null ? dir.getFileName().toString() : "";
                    if (EXCLUDED_DIRS.contains(name)) {
                        return FileVisitResult.SKIP_SUBTREE;
                    }
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                    String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
                    if (name.endsWith(".class")) {
                        return FileVisitResult.CONTINUE;
                    }
                    Path rel = root.relativize(file);
                    byte[] bytes = Files.readAllBytes(file);
                    fileHashes.add(rel.toString().replace('\\', '/') + ":" + HashUtils.sha256Hex(bytes));
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            throw new IllegalStateException("Failed to walk project files", e);
        }

        fileHashes.sort(Comparator.naturalOrder());
        return HashUtils.sha256Hex(String.join("\n", fileHashes));
    }

    private static String runAndTrim(Path cwd, String... command) {
        try {
            Process process = new ProcessBuilder(command)
                    .directory(cwd.toFile())
                    .redirectErrorStream(true)
                    .start();
            byte[] out = process.getInputStream().readAllBytes();
            int code = process.waitFor();
            if (code != 0) {
                return null;
            }
            return new String(out, StandardCharsets.UTF_8).trim();
        } catch (Exception e) {
            return null;
        }
    }
}
