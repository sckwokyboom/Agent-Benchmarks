package dev.codefixes.bench.io.blob;

import dev.codefixes.bench.core.model.BlobRef;

import java.io.IOException;
import java.io.InputStream;

public interface BlobStore {
    BlobRef put(byte[] bytes) throws IOException;

    InputStream get(BlobRef ref) throws IOException;

    boolean exists(BlobRef ref);

    byte[] getBytes(BlobRef ref) throws IOException;
}
