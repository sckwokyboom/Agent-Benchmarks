package dev.codefixes.bench.io.artifact;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class RotatingJsonlZstdWriter<T> implements ArtifactWriter<T> {
    private final Path outputDir;
    private final ObjectMapper mapper;
    private final long maxRecordsPerPart;
    private final long maxBytesPerPart;

    private int partNo = 0;
    private JsonlZstdArtifactWriter<T> current;

    public RotatingJsonlZstdWriter(Path outputDir, ObjectMapper mapper, long maxRecordsPerPart, long maxBytesPerPart) throws IOException {
        this.outputDir = outputDir;
        this.mapper = mapper;
        this.maxRecordsPerPart = maxRecordsPerPart;
        this.maxBytesPerPart = maxBytesPerPart;
        Files.createDirectories(outputDir);
        rotate();
    }

    @Override
    public void write(T value) throws Exception {
        if (current.recordsWritten() >= maxRecordsPerPart || current.bytesWritten() >= maxBytesPerPart) {
            rotate();
        }
        current.write(value);
    }

    private void rotate() throws IOException {
        if (current != null) {
            current.close();
        }
        Path file = outputDir.resolve(String.format("part-%05d.jsonl.zst", partNo++));
        current = new JsonlZstdArtifactWriter<>(file, mapper);
    }

    @Override
    public void close() throws Exception {
        if (current != null) {
            current.close();
        }
    }
}
