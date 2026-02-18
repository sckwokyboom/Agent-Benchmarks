package dev.codefixes.bench.io.blob;

import dev.codefixes.bench.core.model.BlobRef;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class FileSystemBlobStoreTest {
    @TempDir
    Path tempDir;

    @Test
    void storesAndReadsBlobByContentHash() throws Exception {
        FileSystemBlobStore store = new FileSystemBlobStore(tempDir);

        BlobRef ref1 = store.put("hello".getBytes(StandardCharsets.UTF_8));
        BlobRef ref2 = store.put("hello".getBytes(StandardCharsets.UTF_8));

        assertThat(ref1).isEqualTo(ref2);
        assertThat(store.exists(ref1)).isTrue();
        assertThat(new String(store.getBytes(ref1), StandardCharsets.UTF_8)).isEqualTo("hello");
    }
}
