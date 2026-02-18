package dev.codefixes.bench.io.blob;

import dev.codefixes.bench.core.model.BlobRef;
import dev.codefixes.bench.core.pipeline.StageContext;

import java.io.IOException;

public class BlobGatewayAdapter implements StageContext.BlobGateway {
    private final BlobStore blobStore;

    public BlobGatewayAdapter(BlobStore blobStore) {
        this.blobStore = blobStore;
    }

    @Override
    public BlobRef put(byte[] bytes) throws IOException {
        return blobStore.put(bytes);
    }

    @Override
    public byte[] get(BlobRef ref) throws IOException {
        return blobStore.getBytes(ref);
    }

    @Override
    public boolean exists(BlobRef ref) {
        return blobStore.exists(ref);
    }
}
