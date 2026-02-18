package dev.codefixes.bench.io.resume;

import dev.codefixes.bench.core.model.StageOutputRecord;
import dev.codefixes.bench.io.artifact.JsonlZstdDirectoryReader;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.HashSet;
import java.util.Set;

public class StageResumeState {
    private final Path stateDir;
    private final Path keysFile;
    private final Set<String> keys = new HashSet<>();
    private BufferedWriter writer;

    public StageResumeState(Path stageDir) {
        this.stateDir = stageDir.resolve("_state");
        this.keysFile = stateDir.resolve("keys.txt");
    }

    public void loadOrRebuild(Path stageDir, Class<? extends StageOutputRecord> type, com.fasterxml.jackson.databind.ObjectMapper mapper) {
        try {
            Files.createDirectories(stateDir);
            if (Files.exists(keysFile)) {
                for (String line : Files.readAllLines(keysFile, StandardCharsets.UTF_8)) {
                    if (!line.isBlank()) {
                        keys.add(line);
                    }
                }
            } else {
                JsonlZstdDirectoryReader<? extends StageOutputRecord> reader = new JsonlZstdDirectoryReader<>(stageDir, mapper, type);
                reader.stream().forEach(record -> keys.add(keyFor(record)));
                Files.write(keysFile, keys, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
            }
            writer = Files.newBufferedWriter(keysFile, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load resume state", e);
        }
    }

    public boolean contains(StageOutputRecord record) {
        return keys.contains(keyFor(record));
    }

    public boolean contains(String key) {
        return keys.contains(key);
    }

    public void append(StageOutputRecord record) {
        append(keyFor(record));
    }

    public void append(String key) {
        if (keys.add(key)) {
            try {
                writer.write(key);
                writer.newLine();
                writer.flush();
            } catch (IOException e) {
                throw new IllegalStateException("Failed to append resume key", e);
            }
        }
    }

    public void close() {
        if (writer != null) {
            try {
                writer.close();
            } catch (IOException ignored) {
            }
        }
    }

    public static String keyFor(StageOutputRecord record) {
        return keyFor(record.stageHeader().sampleId(), record.stageHeader().stageConfigFingerprint(), record.stageHeader().inputFingerprint());
    }

    public static String keyFor(String sampleId, String stageConfigFp, String inputFp) {
        return sampleId + "|" + stageConfigFp + "|" + inputFp;
    }
}
