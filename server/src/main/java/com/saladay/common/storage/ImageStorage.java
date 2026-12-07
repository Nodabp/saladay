package com.saladay.common.storage;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import com.saladay.common.config.AppProperties;
import com.saladay.common.web.ApiException;
import com.saladay.common.web.ErrorCode;

/**
 * Images on the server's local disk under {@code app.storage.root}; the DB keeps only the
 * relative path (e.g. {@code menus/3f2a....webp}), served under {@code /files/**}.
 * File names are generated, the type is taken from the file's magic bytes (not the client's
 * name or content type), and every path is checked to stay inside the root.
 */
@Component
public class ImageStorage {

    private static final Logger log = LoggerFactory.getLogger(ImageStorage.class);

    private final Path root;
    private final long maxBytes;

    public ImageStorage(AppProperties properties) {
        this.root = Path.of(properties.storage().root()).toAbsolutePath().normalize();
        this.maxBytes = properties.admin().maxImageBytes();
    }

    /**
     * Stores the upload under {@code directory}. Inside a transaction the file is removed again
     * if the transaction rolls back.
     *
     * @return the relative path to keep in the DB
     */
    public String store(MultipartFile file, String directory) {
        if (file == null || file.isEmpty() || file.getSize() > maxBytes) {
            throw new ApiException(ErrorCode.INVALID_IMAGE);
        }
        String extension;
        try (InputStream in = file.getInputStream()) {
            extension = sniffExtension(in.readNBytes(12));
        } catch (IOException e) {
            throw new ApiException(ErrorCode.INVALID_IMAGE);
        }
        if (extension == null) {
            throw new ApiException(ErrorCode.INVALID_IMAGE);
        }
        String relative = directory + "/" + UUID.randomUUID() + "." + extension;
        Path target = resolve(relative);
        try {
            Files.createDirectories(target.getParent());
            Path temp = Files.createTempFile(target.getParent(), ".upload-", ".tmp");
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, temp, StandardCopyOption.REPLACE_EXISTING);
            }
            Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new IllegalStateException("could not store image " + relative, e);
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) {
                        deleteNow(relative);
                    }
                }
            });
        }
        return relative;
    }

    /** Deletes the file after the surrounding transaction commits (immediately without one). */
    public void deleteAfterCommit(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    deleteNow(relativePath);
                }
            });
        } else {
            deleteNow(relativePath);
        }
    }

    public boolean exists(String relativePath) {
        return Files.isRegularFile(resolve(relativePath));
    }

    private void deleteNow(String relativePath) {
        try {
            Files.deleteIfExists(resolve(relativePath));
        } catch (IOException | IllegalArgumentException e) {
            log.warn("Could not delete image {}: {}", relativePath, e.getMessage());
        }
    }

    private Path resolve(String relativePath) {
        Path path = root.resolve(relativePath).normalize();
        if (!path.startsWith(root)) {
            throw new IllegalArgumentException("path escapes storage root: " + relativePath);
        }
        return path;
    }

    /** jpg / png / gif / webp by signature, otherwise null. */
    static String sniffExtension(byte[] head) {
        if (startsWith(head, 0xFF, 0xD8, 0xFF)) {
            return "jpg";
        }
        if (startsWith(head, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)) {
            return "png";
        }
        if (startsWith(head, 'G', 'I', 'F', '8')) {
            return "gif";
        }
        if (head.length >= 12 && startsWith(head, 'R', 'I', 'F', 'F')
                && Arrays.equals(Arrays.copyOfRange(head, 8, 12), new byte[]{'W', 'E', 'B', 'P'})) {
            return "webp";
        }
        return null;
    }

    private static boolean startsWith(byte[] data, int... prefix) {
        if (data.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if ((data[i] & 0xFF) != prefix[i]) {
                return false;
            }
        }
        return true;
    }
}
