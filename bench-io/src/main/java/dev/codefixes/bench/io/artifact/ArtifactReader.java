package dev.codefixes.bench.io.artifact;

import java.util.stream.Stream;

public interface ArtifactReader<T> extends AutoCloseable {
    Stream<T> stream();

    @Override
    void close() throws Exception;
}
