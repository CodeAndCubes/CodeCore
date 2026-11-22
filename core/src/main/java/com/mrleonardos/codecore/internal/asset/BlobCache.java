package com.mrleonardos.codecore.internal.asset;

import java.io.IOException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongSupplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.mrleonardos.codecore.api.asset.Sha256;

public final class BlobCache {

    private static final String EXTENSION = ".blob";
    private static final String TEMPORARY_SUFFIX = ".tmp";
    private static final AtomicLong TEMPORARY = new AtomicLong();

    private final Path directory;
    private final LongSupplier budgetBytes;

    public BlobCache(Path directory, LongSupplier budgetBytes) {
        this.directory = directory;
        this.budgetBytes = budgetBytes;
    }

    public Path directory() {
        return directory;
    }

    public boolean contains(String sha256) {
        return Sha256.isHex(sha256) && Files.isRegularFile(fileFor(sha256));
    }

    public byte[] read(String sha256) {
        if (!Sha256.isHex(sha256)) {
            return null;
        }
        Path file = fileFor(sha256);
        if (!Files.isRegularFile(file)) {
            return null;
        }
        byte[] data;
        try {
            data = Files.readAllBytes(file);
        } catch (IOException unreadable) {
            return null;
        }
        if (!Sha256.hex(data)
            .equals(sha256)) {
            delete(file);
            return null;
        }
        touch(file);
        return data;
    }

    public String put(byte[] data) throws IOException {
        String sha256 = Sha256.hex(data);
        Path file = fileFor(sha256);
        if (Files.isRegularFile(file)) {
            touch(file);
            return sha256;
        }
        Files.createDirectories(directory);
        Path temporary = file.resolveSibling(
            sha256 + "." + Long.toString(TEMPORARY.incrementAndGet()) + TEMPORARY_SUFFIX);
        Files.write(temporary, data);
        try {
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (FileSystemException taken) {
            delete(temporary);
            if (!Files.isRegularFile(file)) {
                throw taken;
            }
        }
        enforceBudget(sha256);
        return sha256;
    }

    private void enforceBudget(String keep) {
        long budget = budgetBytes.getAsLong();
        List<Path> blobs;
        try (Stream<Path> listed = Files.list(directory)) {
            blobs = listed.filter(
                path -> path.getFileName()
                    .toString()
                    .endsWith(EXTENSION))
                .collect(Collectors.toList());
        } catch (IOException unreadable) {
            return;
        }
        long total = 0L;
        for (Path blob : blobs) {
            total += sizeOf(blob);
        }
        if (total <= budget) {
            return;
        }
        List<Path> candidates = new ArrayList<>(blobs);
        candidates.remove(fileFor(keep));
        candidates.sort(Comparator.comparingLong(BlobCache::lastModified));
        for (Path blob : candidates) {
            if (total <= budget) {
                return;
            }
            long size = sizeOf(blob);
            if (delete(blob)) {
                total -= size;
            }
        }
    }

    private Path fileFor(String sha256) {
        return directory.resolve(sha256 + EXTENSION);
    }

    private static void touch(Path file) {
        try {
            Files.setLastModifiedTime(file, FileTime.fromMillis(System.currentTimeMillis()));
        } catch (IOException untouched) {
            return;
        }
    }

    private static long lastModified(Path file) {
        try {
            return Files.getLastModifiedTime(file)
                .toMillis();
        } catch (IOException unreadable) {
            return 0L;
        }
    }

    private static long sizeOf(Path file) {
        try {
            return Files.size(file);
        } catch (IOException missing) {
            return 0L;
        }
    }

    private static boolean delete(Path file) {
        try {
            return Files.deleteIfExists(file);
        } catch (IOException stuck) {
            return false;
        }
    }
}
