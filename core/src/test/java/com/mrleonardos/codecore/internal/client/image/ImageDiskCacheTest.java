package com.mrleonardos.codecore.internal.client.image;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.FileTime;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.mrleonardos.codecore.api.client.image.ImageFit;
import com.mrleonardos.codecore.api.client.image.ImageLimits;
import com.mrleonardos.codecore.api.client.image.ImageRequest;
import com.mrleonardos.codecore.api.client.image.ImageSource;

class ImageDiskCacheTest {

    private static final String EXTENSION = ".blob";

    @TempDir
    Path directory;

    @Test
    @DisplayName("ключ кэша собирается из полей: размер и вписывание не путаются, равная просьба находит файл")
    void keyIsBuiltFromTheFields() throws IOException {
        withBudget(ImageLimits.MAX_DISK_CACHE_BYTES);
        ImageDiskCache cache = new ImageDiskCache(directory);
        ImageSource source = ImageSource.url("https://site/av/Steve.png");
        ImageRequest request = ImageRequest.of(source, 64);
        cache.write(request, new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB));

        assertNotNull(cache.read(request), "та же просьба читает свой файл");
        assertNotNull(cache.read(ImageRequest.of(source, 64)), "равная просьба тоже находит файл");
        assertNull(cache.read(request.fit(ImageFit.CONTAIN)), "другое вписывание это другой файл");
        assertNull(cache.read(ImageRequest.of(source, 32)), "другой размер это другой файл");
    }

    @Test
    @DisplayName("повреждённый блоб удаляется, а не отдаётся")
    void corruptedEntryIsDropped() throws IOException {
        withBudget(ImageLimits.MAX_DISK_CACHE_BYTES);
        ImageDiskCache cache = new ImageDiskCache(directory);
        ImageRequest request = request(64);
        cache.write(request, noise(8, 8));

        Path stored = onlyImage();
        Files.write(stored, new byte[] { 1 }, StandardOpenOption.APPEND);

        assertNull(cache.read(request), "битая запись не читается");
        assertTrue(imageFiles().isEmpty(), "битый блоб удаляется");
    }

    @Test
    @DisplayName("ссылка без своего блоба не читается и удаляется")
    void refWithoutBlobIsDropped() throws IOException {
        withBudget(ImageLimits.MAX_DISK_CACHE_BYTES);
        ImageDiskCache cache = new ImageDiskCache(directory);
        ImageRequest request = request(64);
        cache.write(request, noise(8, 8));
        assertTrue(refFiles().size() == 1, "ссылка на месте");

        Files.delete(onlyImage());

        assertNull(cache.read(request), "без блоба читать нечего");
        assertTrue(refFiles().isEmpty(), "висячая ссылка удаляется");
    }

    @Test
    @DisplayName("поверх бюджета уходят самые давние записи")
    void oldestEntriesLeaveFirst() throws IOException {
        withBudget(ImageLimits.MAX_DISK_CACHE_BYTES);
        ImageDiskCache cache = new ImageDiskCache(directory);
        ImageRequest big = request(64);
        ImageRequest small = request(32);
        cache.write(big, noise(128, 128));
        Path stored = onlyImage();
        assertTrue(Files.size(stored) > 1024, "шумовая картинка занимает больше килобайта");
        Files.setLastModifiedTime(stored, FileTime.fromMillis(1000L));

        withBudget(1024);
        cache.write(small, new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB));

        assertNull(cache.read(big), "давняя запись вытеснена");
        assertNotNull(cache.read(small), "свежая запись осталась");
    }

    @Test
    @DisplayName("чтение обновляет время записи, и вытеснение видит использование")
    void readRefreshesTheUsageTime() throws IOException {
        withBudget(ImageLimits.MAX_DISK_CACHE_BYTES);
        ImageDiskCache cache = new ImageDiskCache(directory);
        ImageRequest first = request(64);
        ImageRequest second = ImageRequest.of(ImageSource.url("https://site/av/Alex.png"), 64);
        cache.write(first, noise(128, 128));
        cache.write(second, new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB));
        ageAllImages();
        assertNotNull(cache.read(first), "чтение возвращает картинку");
        Path touched = onlyImageOf(first, second);
        assertTrue(
            Files.getLastModifiedTime(touched)
                .toMillis() > 1000L,
            "время использования обновлено");
    }

    @Test
    @DisplayName("параллельные записи одного ключа не портят друг друга и не оставляют временных файлов")
    void parallelWritesShareTheKeySafely() throws Exception {
        withBudget(ImageLimits.MAX_DISK_CACHE_BYTES);
        ImageDiskCache cache = new ImageDiskCache(directory);
        ImageRequest request = request(64);
        int rounds = 8;
        CountDownLatch start = new CountDownLatch(1);
        List<IOException> failures = new CopyOnWriteArrayList<>();
        Thread red = new Thread(writer(cache, request, rounds, start, failures, 0xFFFF0000));
        Thread blue = new Thread(writer(cache, request, rounds, start, failures, 0xFF0000FF));
        red.start();
        blue.start();
        start.countDown();
        red.join();
        blue.join();

        assertTrue(failures.isEmpty(), () -> "записи падали: " + failures.get(0));
        assertNotNull(cache.read(request), "запись под ключ жива");
        assertTrue(temporaryFiles().isEmpty(), "временных файлов не осталось");
    }

    @Test
    @DisplayName("файлы прежней раскладки убираются при запуске кэша")
    void legacyLayoutIsDropped() throws IOException {
        Files.createDirectories(directory);
        Files.write(directory.resolve("0a1b.png"), new byte[] { 1, 2, 3 });
        Files.write(directory.resolve("0a1b.sha256"), new byte[] { 4 });

        new ImageDiskCache(directory);

        assertTrue(listFiles(".png").isEmpty(), "картинки прежней раскладки удалены");
        assertTrue(listFiles(".sha256").isEmpty(), "сводки прежней раскладки удалены");
    }

    private static Runnable writer(ImageDiskCache cache, ImageRequest request, int rounds, CountDownLatch start,
        List<IOException> failures, int color) {
        return () -> {
            try {
                start.await();
                for (int round = 0; round < rounds; round++) {
                    cache.write(request, plain(8 + round, color));
                }
            } catch (IOException failure) {
                failures.add(failure);
            } catch (InterruptedException waiting) {
                Thread.currentThread()
                    .interrupt();
            }
        };
    }

    private static BufferedImage plain(int side, int color) {
        BufferedImage image = new BufferedImage(side, side, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < side; y++) {
            for (int x = 0; x < side; x++) {
                image.setRGB(x, y, color);
            }
        }
        return image;
    }

    private List<Path> temporaryFiles() throws IOException {
        try (Stream<Path> walked = Files.walk(directory)) {
            return walked.filter(
                file -> file.toString()
                    .endsWith(".tmp"))
                .collect(Collectors.toList());
        }
    }

    private List<Path> refFiles() throws IOException {
        Path refs = directory.resolve("refs");
        if (!Files.isDirectory(refs)) {
            return Collections.emptyList();
        }
        try (Stream<Path> listed = Files.list(refs)) {
            return listed.collect(Collectors.toList());
        }
    }

    private static ImageRequest request(int size) {
        return ImageRequest.of(ImageSource.url("https://site/av/Steve.png"), size);
    }

    private static BufferedImage noise(int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Random random = new Random(42L);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                image.setRGB(x, y, random.nextInt());
            }
        }
        return image;
    }

    private void withBudget(int bytes) {
        ImageLimits factory = ImageLimits.factory();
        ImageLimits.install(
            new ImageLimits(
                factory.maxBytes(),
                factory.maxSourcePixels(),
                factory.maxSize(),
                factory.maxHandles(),
                factory.connectTimeoutMs(),
                factory.readTimeoutMs(),
                bytes,
                factory.blockPrivateNetworks(),
                factory.allowedHosts()));
    }

    private List<Path> imageFiles() throws IOException {
        return listFiles(EXTENSION);
    }

    private List<Path> listFiles(String extension) throws IOException {
        try (Stream<Path> listed = Files.list(directory)) {
            return listed.filter(
                file -> file.toString()
                    .endsWith(extension))
                .collect(Collectors.toList());
        }
    }

    private Path onlyImage() throws IOException {
        List<Path> files = imageFiles();
        assertTrue(files.size() == 1, "в кэше ровно одна запись");
        return files.get(0);
    }

    private Path onlyImageOf(ImageRequest first, ImageRequest second) throws IOException {
        List<Path> files = imageFiles();
        assertTrue(files.size() == 2, "обе записи на месте");
        return newerOf(files.get(0), files.get(1));
    }

    private static Path newerOf(Path left, Path right) throws IOException {
        return Files.getLastModifiedTime(left)
            .toMillis()
            > Files.getLastModifiedTime(right)
                .toMillis() ? left : right;
    }

    private void ageAllImages() throws IOException {
        for (Path file : imageFiles()) {
            Files.setLastModifiedTime(file, FileTime.fromMillis(1000L));
        }
    }
}
