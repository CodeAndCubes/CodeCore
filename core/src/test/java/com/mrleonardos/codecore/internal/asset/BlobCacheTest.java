package com.mrleonardos.codecore.internal.asset;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.FileTime;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.mrleonardos.codecore.api.asset.Sha256;

class BlobCacheTest {

    @TempDir
    Path directory;

    private final AtomicLong budget = new AtomicLong(1_000_000L);

    @Test
    @DisplayName("блоб лежит под sha256 содержимого и читается обратно")
    void blobIsAddressedByItsContent() throws IOException {
        BlobCache cache = new BlobCache(directory, budget::get);
        byte[] data = "полотно".getBytes(StandardCharsets.UTF_8);

        String sha256 = cache.put(data);

        assertEquals(Sha256.hex(data), sha256);
        assertTrue(cache.contains(sha256));
        assertArrayEquals(data, cache.read(sha256));
    }

    @Test
    @DisplayName("испорченный блоб не отдаётся и удаляется")
    void corruptedBlobIsDropped() throws IOException {
        BlobCache cache = new BlobCache(directory, budget::get);
        String sha256 = cache.put(new byte[] { 1, 2, 3 });
        Files.write(directory.resolve(sha256 + ".blob"), new byte[] { 9 }, StandardOpenOption.APPEND);

        assertNull(cache.read(sha256));
        assertFalse(cache.contains(sha256));
    }

    @Test
    @DisplayName("чужое имя вместо sha256 не читается и не ищется")
    void malformedHashIsRefused() {
        BlobCache cache = new BlobCache(directory, budget::get);

        assertNull(cache.read("../../server.properties"));
        assertFalse(cache.contains("ABC"));
    }

    @Test
    @DisplayName("поверх бюджета уходят давние блобы, а только что положенный остаётся")
    void oldestBlobsLeaveFirst() throws IOException {
        BlobCache cache = new BlobCache(directory, budget::get);
        String old = cache.put(new byte[600]);
        Files.setLastModifiedTime(directory.resolve(old + ".blob"), FileTime.fromMillis(1000L));
        budget.set(1000L);

        String fresh = cache.put(new byte[700]);

        assertFalse(cache.contains(old), "давний блоб вытеснен");
        assertTrue(cache.contains(fresh), "свежий остался, хоть один и съедает почти весь бюджет");
    }
}
