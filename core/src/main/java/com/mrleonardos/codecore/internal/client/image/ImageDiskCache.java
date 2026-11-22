package com.mrleonardos.codecore.internal.client.image;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;

import javax.imageio.ImageIO;

import com.mrleonardos.codecore.api.asset.Sha256;
import com.mrleonardos.codecore.api.client.image.ImageLimits;
import com.mrleonardos.codecore.api.client.image.ImageRequest;
import com.mrleonardos.codecore.internal.asset.BlobCache;

/**
 * Готовые картинки на диске.
 *
 * <p>
 * Хранится результат обработки, а не исходник: он уже нужного размера, всегда png и читается мгновенно.
 * Ключ собирается из адреса, размера и способа вписывания с префиксом формата ключа, поэтому один и тот же
 * аватар в двух размерах не путается сам с собой, а смена формата ключа не читает чужие файлы.
 *
 * <p>
 * Байты лежат в {@link BlobCache} под sha256 своего содержимого, а ключ ведёт к ним маленьким файлом
 * ссылки, который заменяется целиком. Две записи одного ключа поэтому не калечат друг друга: каждая
 * кладёт свой целый блоб, и ссылка всегда указывает на один из них. Место ограничено бюджетом из секции
 * {@code [images]}.
 */
final class ImageDiskCache {

    private static final String FORMAT = "png";
    private static final String REFS = "refs";
    private static final String[] LEGACY_EXTENSIONS = { ".png", ".sha256" };
    private static final String REF_EXTENSION = ".ref";
    private static final String TEMPORARY_SUFFIX = ".tmp";
    private static final String KEY_VERSION = "v3";
    private static final char KEY_SEPARATOR = '\n';
    private static final AtomicLong TEMPORARY = new AtomicLong();

    private final BlobCache blobs;
    private final Path refs;

    ImageDiskCache(Path directory) {
        this.blobs = new BlobCache(
            directory,
            () -> ImageLimits.current()
                .maxDiskCacheBytes());
        this.refs = directory.resolve(REFS);
        dropLegacyLayout(directory);
    }

    private static void dropLegacyLayout(Path directory) {
        if (!Files.isDirectory(directory)) {
            return;
        }
        try (Stream<Path> listed = Files.list(directory)) {
            listed.filter(ImageDiskCache::legacy)
                .forEach(ImageDiskCache::delete);
        } catch (IOException unreadable) {
            return;
        }
    }

    private static boolean legacy(Path file) {
        String name = file.getFileName()
            .toString();
        for (String extension : LEGACY_EXTENSIONS) {
            if (name.endsWith(extension)) {
                return true;
            }
        }
        return false;
    }

    BufferedImage read(ImageRequest request) {
        Path ref = refFor(request);
        String sha256 = readRef(ref);
        if (sha256 == null) {
            return null;
        }
        byte[] stored = blobs.read(sha256);
        if (stored == null) {
            delete(ref);
            return null;
        }
        try {
            return ImageIO.read(new ByteArrayInputStream(stored));
        } catch (IOException broken) {
            return null;
        }
    }

    void write(ImageRequest request, BufferedImage image) throws IOException {
        ByteArrayOutputStream encoded = new ByteArrayOutputStream();
        if (!ImageIO.write(image, FORMAT, encoded)) {
            throw new IOException("No png writer is available");
        }
        String sha256 = blobs.put(encoded.toByteArray());
        Files.createDirectories(refs);
        Path ref = refFor(request);
        Path temporary = ref.resolveSibling(
            ref.getFileName() + "." + Long.toString(TEMPORARY.incrementAndGet()) + TEMPORARY_SUFFIX);
        Files.write(temporary, sha256.getBytes(StandardCharsets.US_ASCII));
        try {
            Files.move(temporary, ref, StandardCopyOption.REPLACE_EXISTING);
        } catch (FileSystemException taken) {
            delete(temporary);
        }
    }

    private static String readRef(Path ref) {
        if (!Files.isRegularFile(ref)) {
            return null;
        }
        try {
            String sha256 = new String(Files.readAllBytes(ref), StandardCharsets.US_ASCII);
            return Sha256.isHex(sha256) ? sha256 : null;
        } catch (IOException unreadable) {
            return null;
        }
    }

    private Path refFor(ImageRequest request) {
        return refs.resolve(Sha256.hex(key(request)) + REF_EXTENSION);
    }

    private static boolean delete(Path file) {
        try {
            return Files.deleteIfExists(file);
        } catch (IOException stuck) {
            return false;
        }
    }

    private static String key(ImageRequest request) {
        return KEY_VERSION + KEY_SEPARATOR
            + request.source()
                .value()
            + KEY_SEPARATOR
            + request.size()
            + KEY_SEPARATOR
            + request.fit()
                .name();
    }
}
