package dev.codefixes.bench.runner;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.codefixes.bench.core.model.RunManifest;
import dev.codefixes.bench.core.util.JsonMappers;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class ManifestStore {
    private final ObjectMapper mapper = JsonMappers.json();

    public void write(Path path, RunManifest manifest) {
        try {
            Files.createDirectories(path.getParent());
            mapper.writerWithDefaultPrettyPrinter().writeValue(path.toFile(), manifest);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to write manifest", e);
        }
    }
}
