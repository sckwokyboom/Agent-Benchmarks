package dev.codefixes.bench.io.artifact;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

public class JsonlZstdDirectoryReader<T> {
    private final Path dir;
    private final ObjectMapper mapper;
    private final Class<T> type;

    public JsonlZstdDirectoryReader(Path dir, ObjectMapper mapper, Class<T> type) {
        this.dir = dir;
        this.mapper = mapper;
        this.type = type;
    }

    public Stream<T> stream() {
        try {
            List<Path> files;
            try (Stream<Path> stream = Files.list(dir)) {
                files = stream
                        .filter(p -> p.getFileName().toString().startsWith("part-") && p.getFileName().toString().endsWith(".jsonl.zst"))
                        .sorted(Comparator.comparing(Path::toString))
                        .toList();
            }
            return files.stream().flatMap(path -> {
                try {
                    JsonlZstdArtifactReader<T> reader = new JsonlZstdArtifactReader<>(path, mapper, type);
                    return reader.stream().onClose(() -> {
                        try {
                            reader.close();
                        } catch (Exception ignored) {
                        }
                    });
                } catch (IOException e) {
                    throw new IllegalStateException("Failed to open part file " + path, e);
                }
            });
        } catch (IOException e) {
            throw new IllegalStateException("Failed to list artifact directory " + dir, e);
        }
    }
}
