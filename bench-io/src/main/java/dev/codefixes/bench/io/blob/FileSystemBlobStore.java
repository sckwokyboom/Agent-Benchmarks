package dev.codefixes.bench.io.blob;

import dev.codefixes.bench.core.model.BlobRef;
import dev.codefixes.bench.core.util.HashUtils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;

public class FileSystemBlobStore implements BlobStore {
    private final Path root;

    public FileSystemBlobStore(Path root) {
        this.root = root;
    }

    @Override
    public BlobRef put(byte[] bytes) throws IOException {
        String hash = HashUtils.sha256Hex(bytes);
        BlobRef ref = BlobRef.sha256(hash);
        Path path = resolve(ref);
        if (Files.exists(path)) {
            return ref;
        }

        Files.createDirectories(path.getParent());
        Path temp = Files.createTempFile(path.getParent(), "blob-", ".tmp");
        Files.write(temp, bytes, StandardOpenOption.TRUNCATE_EXISTING);
        try {
            Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException moveEx) {
            if (!Files.exists(path)) {
                throw moveEx;
            }
            Files.deleteIfExists(temp);
        }
        return ref;
    }

    @Override
    public InputStream get(BlobRef ref) throws IOException {
        return Files.newInputStream(resolve(ref));
    }

    @Override
    public boolean exists(BlobRef ref) {
        return Files.exists(resolve(ref));
    }

    @Override
    public byte[] getBytes(BlobRef ref) throws IOException {
        return Files.readAllBytes(resolve(ref));
    }

    private Path resolve(BlobRef ref) {
        if (!"sha256".equals(ref.algorithm())) {
            throw new IllegalArgumentException("Unsupported algorithm: " + ref.algorithm());
        }
        String hash = ref.hash();
        if (hash.length() < 4) {
            throw new IllegalArgumentException("Invalid hash: " + hash);
        }
        return root.resolve("sha256")
                .resolve(hash.substring(0, 2))
                .resolve(hash.substring(2, 4))
                .resolve(hash);
    }
}
