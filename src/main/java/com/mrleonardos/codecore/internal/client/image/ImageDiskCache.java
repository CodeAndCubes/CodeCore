package com.mrleonardos.codecore.internal.client.image;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.imageio.ImageIO;

import com.mrleonardos.codecore.api.client.image.ImageLimits;
import com.mrleonardos.codecore.api.client.image.ImageRequest;

/**
 * Готовые картинки на диске.
 *
 * <p>
 * Хранится результат обработки, а не исходник: он уже нужного размера, всегда png и читается мгновенно.
 * Имя файла собирается из адреса, размера и способа вписывания с префиксом формата ключа, поэтому один и
 * тот же аватар в двух размерах не путается сам с собой, а смена формата ключа не читает чужие файлы.
 *
 * <p>
 * Целостность проверяется сводкой sha256 рядом с файлом: битую запись кэш удаляет и не отдаёт, иначе
 * испорченный файл пересчитывался бы заново при каждом чтении. Сводка без своей картинки это мусор от
 * сбоя записи, она убирается при следующем обходе. Две записи одного ключа не калечат друг друга:
 * временные имена уникальны, а проигравшая перестановка уступает запись победителя. Место на диске
 * ограничено бюджетом из секции {@code [images]}: когда он превышен, самые давние по времени
 * использования записи уходят.
 */
final class ImageDiskCache {

    private static final String DIGEST = "SHA-256";
    private static final String FORMAT = "png";
    private static final String EXTENSION = ".png";
    private static final String HASH_EXTENSION = ".sha256";
    private static final String TEMPORARY_SUFFIX = ".tmp";
    private static final String KEY_VERSION = "v2";
    private static final char KEY_SEPARATOR = '\n';
    private static final char[] HEX_DIGITS = "0123456789abcdef".toCharArray();
    private static final AtomicLong TEMPORARY = new AtomicLong();

    private final Path directory;

    ImageDiskCache(Path directory) {
        this.directory = directory;
    }

    BufferedImage read(ImageRequest request) {
        Path file = fileFor(request);
        if (!Files.isRegularFile(file)) {
            return null;
        }
        byte[] stored;
        try {
            stored = Files.readAllBytes(file);
        } catch (IOException unreadable) {
            return null;
        }
        if (!matches(request, stored)) {
            drop(request);
            return null;
        }
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(stored));
            if (image != null) {
                touch(file);
            }
            return image;
        } catch (IOException broken) {
            return null;
        }
    }

    void write(ImageRequest request, BufferedImage image) throws IOException {
        Files.createDirectories(directory);
        Path file = fileFor(request);
        Path temporary = temporaryFor(file);
        ImageIO.write(image, FORMAT, temporary.toFile());
        byte[] stored = Files.readAllBytes(temporary);
        Path hash = hashFor(request);
        Path hashTemporary = temporaryFor(hash);
        Files.write(hashTemporary, digest(stored).getBytes(StandardCharsets.UTF_8));
        try {
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            Files.move(hashTemporary, hash, StandardCopyOption.REPLACE_EXISTING);
        } catch (FileAlreadyExistsException lost) {
            delete(temporary);
            delete(hashTemporary);
        }
        enforceBudget();
    }

    private boolean matches(ImageRequest request, byte[] stored) {
        Path hash = hashFor(request);
        if (!Files.isRegularFile(hash)) {
            return false;
        }
        try {
            return digest(stored).equals(new String(Files.readAllBytes(hash), StandardCharsets.UTF_8));
        } catch (IOException unreadable) {
            return false;
        }
    }

    private void drop(ImageRequest request) {
        delete(fileFor(request));
        delete(hashFor(request));
    }

    private void touch(Path file) {
        try {
            Files.setLastModifiedTime(file, FileTime.fromMillis(System.currentTimeMillis()));
        } catch (IOException untouched) {
            return;
        }
    }

    private void enforceBudget() {
        long budget = ImageLimits.current()
            .maxDiskCacheBytes();
        List<Path> files = new ArrayList<>();
        List<Path> digests = new ArrayList<>();
        long total = 0L;
        try (Stream<Path> listed = Files.list(directory)) {
            for (Path file : listed.collect(Collectors.toList())) {
                String name = file.getFileName()
                    .toString();
                if (name.endsWith(EXTENSION)) {
                    files.add(file);
                } else if (name.endsWith(HASH_EXTENSION)) {
                    digests.add(file);
                }
            }
        } catch (IOException unreadable) {
            return;
        }
        dropOrphanDigests(files, digests);
        for (Path file : files) {
            total += sizeOf(file);
        }
        if (total <= budget) {
            return;
        }
        files.sort(Comparator.comparingLong(this::lastModified));
        for (Path file : files) {
            if (total <= budget) {
                return;
            }
            long size = sizeOf(file);
            if (delete(file)) {
                delete(hashFor(file));
                total -= size;
            }
        }
    }

    private void dropOrphanDigests(List<Path> files, List<Path> digests) {
        Set<String> names = new HashSet<>();
        for (Path file : files) {
            names.add(baseName(file));
        }
        for (Path digest : digests) {
            if (!names.contains(baseName(digest))) {
                delete(digest);
            }
        }
    }

    private long lastModified(Path file) {
        try {
            return Files.getLastModifiedTime(file)
                .toMillis();
        } catch (IOException unreadable) {
            return 0L;
        }
    }

    private long sizeOf(Path file) {
        try {
            return Files.size(file);
        } catch (IOException missing) {
            return 0L;
        }
    }

    private boolean delete(Path file) {
        try {
            return Files.deleteIfExists(file);
        } catch (IOException stuck) {
            return false;
        }
    }

    private Path fileFor(ImageRequest request) {
        return directory.resolve(name(key(request)) + EXTENSION);
    }

    private Path hashFor(ImageRequest request) {
        return directory.resolve(name(key(request)) + HASH_EXTENSION);
    }

    private static Path temporaryFor(Path file) {
        return file
            .resolveSibling(file.getFileName() + "." + Long.toString(TEMPORARY.incrementAndGet()) + TEMPORARY_SUFFIX);
    }

    private static String baseName(Path file) {
        String name = file.getFileName()
            .toString();
        int dot = name.lastIndexOf('.');
        return dot < 0 ? name : name.substring(0, dot);
    }

    private static Path hashFor(Path imageFile) {
        String fileName = imageFile.getFileName()
            .toString();
        return imageFile.resolveSibling(fileName.substring(0, fileName.length() - EXTENSION.length()) + HASH_EXTENSION);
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

    private static String name(String key) {
        try {
            return hex(
                MessageDigest.getInstance(DIGEST)
                    .digest(key.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is required to cache images", impossible);
        }
    }

    private static String digest(byte[] data) {
        try {
            return hex(
                MessageDigest.getInstance(DIGEST)
                    .digest(data));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is required to cache images", impossible);
        }
    }

    private static String hex(byte[] raw) {
        char[] out = new char[raw.length * 2];
        for (int i = 0; i < raw.length; i++) {
            int value = raw[i] & 0xFF;
            out[i * 2] = HEX_DIGITS[value >>> 4];
            out[i * 2 + 1] = HEX_DIGITS[value & 0x0F];
        }
        return new String(out);
    }
}
