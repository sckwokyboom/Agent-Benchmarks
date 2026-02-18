package dev.codefixes.bench.io.artifact;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.luben.zstd.ZstdOutputStream;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

public class JsonlZstdArtifactWriter<T> implements ArtifactWriter<T> {
    private final ObjectMapper mapper;
    private final ZstdOutputStream zstdOut;
    private final BufferedOutputStream out;
    private long bytesWritten;
    private long recordsWritten;
    private boolean closed;

    public JsonlZstdArtifactWriter(Path outputPath, ObjectMapper mapper) throws IOException {
        this.mapper = mapper;
        Files.createDirectories(outputPath.getParent());
        this.out = new BufferedOutputStream(Files.newOutputStream(
                outputPath,
                StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING,
                StandardOpenOption.WRITE
        ));
        this.zstdOut = new ZstdOutputStream(out, 3);
    }

    @Override
    public void write(T value) throws IOException {
        byte[] line = (mapper.writeValueAsString(value) + "\n").getBytes(StandardCharsets.UTF_8);
        zstdOut.write(line);
        bytesWritten += line.length;
        recordsWritten++;
    }

    public long bytesWritten() {
        return bytesWritten;
    }

    public long recordsWritten() {
        return recordsWritten;
    }

    @Override
    public void close() throws IOException {
        if (closed) {
            return;
        }
        closed = true;
        zstdOut.close();
        out.close();
    }
}
