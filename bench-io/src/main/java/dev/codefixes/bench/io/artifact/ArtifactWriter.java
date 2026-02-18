package dev.codefixes.bench.io.artifact;

public interface ArtifactWriter<T> extends AutoCloseable {
    void write(T value) throws Exception;

    @Override
    void close() throws Exception;
}
