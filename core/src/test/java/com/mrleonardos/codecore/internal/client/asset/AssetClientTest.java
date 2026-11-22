package com.mrleonardos.codecore.internal.client.asset;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.mrleonardos.codecore.api.asset.AssetFailure;
import com.mrleonardos.codecore.api.asset.AssetRef;
import com.mrleonardos.codecore.api.client.asset.AssetCallback;
import com.mrleonardos.codecore.api.util.Scheduler;
import com.mrleonardos.codecore.internal.asset.BlobCache;

class AssetClientTest {

    private static final Logger LOG = LogManager.getLogger(AssetClientTest.class);
    private static final byte[] DATA = "картина целиком".getBytes(StandardCharsets.UTF_8);
    private static final AssetRef REF = AssetRef.of("art/a.png", DATA);

    @TempDir
    Path directory;

    private final List<String> requested = new ArrayList<>();
    private final AtomicLong clock = new AtomicLong(1000L);
    private BlobCache cache;
    private AssetClient client;
    private Result result;

    @BeforeEach
    void setUp() {
        cache = new BlobCache(directory, () -> 1_000_000L);
        client = new AssetClient(cache, requested::add, Runnable::run, new DirectScheduler(), clock::get,
            () -> 60_000L, LOG);
        result = new Result();
    }

    @Test
    @DisplayName("файл из кэша отдаётся без запроса на сервер")
    void cachedFileNeedsNoRequest() throws IOException {
        cache.put(DATA);
        client.manifest("art", true, Collections.singletonList(REF));

        client.fetch(REF.sha256(), result);

        assertArrayEquals(DATA, result.data);
        assertTrue(requested.isEmpty());
    }

    @Test
    @DisplayName("куски собираются в файл, который проверяется и ложится в кэш")
    void chunksAssembleIntoACachedFile() {
        client.manifest("art", true, Collections.singletonList(REF));
        client.fetch(REF.sha256(), result);
        assertEquals(Collections.singletonList(REF.sha256()), requested);

        client.chunk(REF.sha256(), 0, 2, Arrays.copyOfRange(DATA, 0, 10));
        client.chunk(REF.sha256(), 1, 2, Arrays.copyOfRange(DATA, 10, DATA.length));

        assertArrayEquals(DATA, result.data);
        assertTrue(cache.contains(REF.sha256()));
    }

    @Test
    @DisplayName("прогресс растёт с кусками и обнуляется, когда файл готов")
    void progressFollowsTheChunks() {
        client.manifest("art", true, Collections.singletonList(REF));
        client.fetch(REF.sha256(), result);
        assertEquals(0.0F, client.progress(REF.sha256()));

        client.chunk(REF.sha256(), 0, 2, Arrays.copyOfRange(DATA, 0, DATA.length / 2));
        assertEquals((DATA.length / 2) / (float) DATA.length, client.progress(REF.sha256()));
        client.chunk(REF.sha256(), 1, 2, Arrays.copyOfRange(DATA, DATA.length / 2, DATA.length));

        assertEquals(0.0F, client.progress(REF.sha256()));
    }

    @Test
    @DisplayName("мод кладёт свои байты в кэш ядра и достаёт их по хэшу")
    void modKeepsBytesInTheCoreCache() throws IOException {
        String sha256 = client.keep(DATA);

        assertEquals(REF.sha256(), sha256);
        assertArrayEquals(DATA, client.cached(sha256));
    }

    @Test
    @DisplayName("файл не того хэша отброшен и в кэш не попал")
    void wrongBytesAreDropped() {
        client.manifest("art", true, Collections.singletonList(REF));
        client.fetch(REF.sha256(), result);
        byte[] forged = DATA.clone();
        forged[0] ^= 1;

        client.chunk(REF.sha256(), 0, 1, forged);

        assertEquals(AssetFailure.CORRUPT, result.failure);
        assertFalse(cache.contains(REF.sha256()));
    }

    @Test
    @DisplayName("байтов больше, чем в манифесте, это отказ, а не переполнение")
    void oversizedPayloadIsRefused() {
        client.manifest("art", true, Collections.singletonList(REF));
        client.fetch(REF.sha256(), result);

        client.chunk(REF.sha256(), 0, 1, new byte[DATA.length + 1]);

        assertEquals(AssetFailure.CORRUPT, result.failure);
    }

    @Test
    @DisplayName("хэша нет в манифесте: отказ без запроса")
    void unknownHashFailsAtOnce() {
        client.fetch(REF.sha256(), result);

        assertEquals(AssetFailure.UNKNOWN, result.failure);
        assertTrue(requested.isEmpty());
    }

    @Test
    @DisplayName("отказ сервера доходит до всех, кто ждал этот файл")
    void refusalReachesEveryWaiter() {
        Result second = new Result();
        client.manifest("art", true, Collections.singletonList(REF));
        client.fetch(REF.sha256(), result);
        client.fetch(REF.sha256(), second);

        client.refused(REF.sha256(), AssetFailure.SERVER_ERROR);

        assertEquals(1, requested.size(), "запрос ушёл один на двоих");
        assertEquals(AssetFailure.SERVER_ERROR, result.failure);
        assertEquals(AssetFailure.SERVER_ERROR, second.failure);
    }

    @Test
    @DisplayName("без новых кусков скачивание бросается по таймауту")
    void stalledDownloadTimesOut() {
        client.manifest("art", true, Collections.singletonList(REF));
        client.fetch(REF.sha256(), result);

        clock.addAndGet(60_001L);
        client.tick();

        assertEquals(AssetFailure.TIMEOUT, result.failure);
    }

    @Test
    @DisplayName("отключение от сервера отменяет скачивания и забывает манифест")
    void disconnectCancelsEverything() {
        client.manifest("art", true, Collections.singletonList(REF));
        client.fetch(REF.sha256(), result);

        client.disconnected();

        assertEquals(AssetFailure.DISCONNECTED, result.failure);
        assertFalse(client.known(REF.sha256()));
    }

    @Test
    @DisplayName("манифест со сбросом заменяет набор пространства имён целиком")
    void resetManifestReplacesTheNamespace() {
        AssetRef other = AssetRef.of("art/b.png", new byte[] { 1 });
        client.manifest("art", true, Collections.singletonList(REF));

        client.manifest("art", true, Collections.singletonList(other));

        assertFalse(client.known(REF.sha256()));
        assertTrue(client.known(other.sha256()));
    }

    private static final class Result implements AssetCallback {

        private byte[] data;
        private AssetFailure failure;

        @Override
        public void ready(byte[] bytes) {
            data = bytes;
        }

        @Override
        public void failed(AssetFailure reason) {
            failure = reason;
        }
    }

    private static final class DirectScheduler implements Scheduler {

        @Override
        public void onMainThread(Runnable task) {
            task.run();
        }

        @Override
        public void afterTicks(int ticks, Runnable task) {
            task.run();
        }
    }
}
