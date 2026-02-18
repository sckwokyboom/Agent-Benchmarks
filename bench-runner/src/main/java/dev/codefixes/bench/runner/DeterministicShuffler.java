package dev.codefixes.bench.runner;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.codefixes.bench.core.model.SampleRecord;
import dev.codefixes.bench.core.util.HashUtils;
import dev.codefixes.bench.io.artifact.JsonlZstdArtifactReader;
import dev.codefixes.bench.io.artifact.JsonlZstdArtifactWriter;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class DeterministicShuffler {
    private final ObjectMapper mapper;

    public DeterministicShuffler(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public void shuffle(Path inputFile, Path outputFile, long seed, int buckets) throws Exception {
        Path tempDir = Files.createTempDirectory("codefixes-shuffle-");
        Map<Integer, BufferedWriter> writers = new HashMap<>();
        try {
            try (JsonlZstdArtifactReader<SampleRecord> reader = new JsonlZstdArtifactReader<>(inputFile, mapper, SampleRecord.class)) {
                reader.stream().forEach(sample -> {
                    int bucket = bucket(sample.sampleId(), seed, buckets);
                    try {
                        BufferedWriter writer = writers.computeIfAbsent(bucket, b -> {
                            try {
                                Path file = tempDir.resolve("bucket-" + b + ".jsonl");
                                return Files.newBufferedWriter(file, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
                            } catch (IOException e) {
                                throw new IllegalStateException(e);
                            }
                        });
                        writer.write(mapper.writeValueAsString(sample));
                        writer.newLine();
                    } catch (Exception e) {
                        throw new IllegalStateException("Failed to write shuffle bucket", e);
                    }
                });
            }

            for (BufferedWriter writer : writers.values()) {
                writer.close();
            }
            writers.clear();

            try (JsonlZstdArtifactWriter<SampleRecord> output = new JsonlZstdArtifactWriter<>(outputFile, mapper)) {
                for (int b = 0; b < buckets; b++) {
                    Path bucketFile = tempDir.resolve("bucket-" + b + ".jsonl");
                    if (!Files.exists(bucketFile)) {
                        continue;
                    }
                    List<String> lines = Files.readAllLines(bucketFile, StandardCharsets.UTF_8);
                    List<String> sorted = new ArrayList<>(lines);
                    sorted.sort(Comparator.comparing(line -> HashUtils.sha256Hex(seed + "|" + line)));
                    for (String line : sorted) {
                        SampleRecord sample = mapper.readValue(line, SampleRecord.class);
                        output.write(sample);
                    }
                }
            }
        } finally {
            for (BufferedWriter writer : writers.values()) {
                try {
                    writer.close();
                } catch (IOException ignored) {
                }
            }
            deleteDir(tempDir);
        }
    }

    private int bucket(String sampleId, long seed, int buckets) {
        String hash = HashUtils.sha256Hex(seed + "|" + sampleId);
        long value = Long.parseUnsignedLong(hash.substring(0, 16), 16);
        return (int) (Math.floorMod(value, buckets));
    }

    private static void deleteDir(Path path) {
        if (path == null) {
            return;
        }
        try {
            try (var stream = Files.walk(path)) {
                stream.sorted(Comparator.reverseOrder())
                        .forEach(p -> {
                            try {
                                Files.deleteIfExists(p);
                            } catch (IOException ignored) {
                            }
                        });
            }
        } catch (IOException ignored) {
        }
    }
}
