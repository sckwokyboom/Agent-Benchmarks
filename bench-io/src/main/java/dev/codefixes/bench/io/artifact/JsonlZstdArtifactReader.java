package dev.codefixes.bench.io.artifact;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.luben.zstd.ZstdInputStream;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

public class JsonlZstdArtifactReader<T> implements ArtifactReader<T> {
    private final BufferedReader reader;
    private final ObjectMapper mapper;
    private final Class<T> type;

    public JsonlZstdArtifactReader(Path inputPath, ObjectMapper mapper, Class<T> type) throws IOException {
        this.mapper = mapper;
        this.type = type;
        this.reader = new BufferedReader(
                new InputStreamReader(new ZstdInputStream(Files.newInputStream(inputPath)), StandardCharsets.UTF_8)
        );
    }

    @Override
    public Stream<T> stream() {
        return reader.lines().map(line -> {
            try {
                return mapper.readValue(line, type);
            } catch (IOException e) {
                throw new IllegalStateException("Failed to parse JSONL line", e);
            }
        });
    }

    @Override
    public void close() throws IOException {
        reader.close();
    }
}
