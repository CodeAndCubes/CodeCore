package com.mrleonardos.codecore.internal.client.image;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.mrleonardos.codecore.api.client.image.ImageLimits;
import com.mrleonardos.codecore.internal.config.ImagesSection;

class ImageBudgetTest {

    private static final Logger LOG = LogManager.getLogger(ImageBudgetTest.class);

    @Test
    @DisplayName("заводская секция даёт заводские пределы")
    void factorySectionGivesFactoryLimits() {
        ImageLimits limits = ImageBudget.of(new ImagesSection(), LOG);

        assertEquals(ImageLimits.MAX_BYTES, limits.maxBytes());
        assertEquals(ImageLimits.MAX_SOURCE_PIXELS, limits.maxSourcePixels());
        assertEquals(ImageLimits.MAX_SIZE, limits.maxSize());
        assertEquals(ImageLimits.MAX_HANDLES, limits.maxHandles());
        assertEquals(ImageLimits.CONNECT_TIMEOUT_MS, limits.connectTimeoutMs());
        assertEquals(ImageLimits.READ_TIMEOUT_MS, limits.readTimeoutMs());
        assertEquals(ImageLimits.MAX_DISK_CACHE_BYTES, limits.maxDiskCacheBytes());
        assertTrue(limits.blockPrivateNetworks(), "приватные сети закрыты по умолчанию");
        assertTrue(
            limits.allowedHosts()
                .isEmpty(),
            "список хостов по умолчанию пуст");
    }

    @Test
    @DisplayName("настройка опускает потолок")
    void settingLowersTheCeiling() {
        ImagesSection section = new ImagesSection();
        section.maxBytes = 64 * 1024;
        section.maxSize = 128;
        section.maxHandles = 32;
        section.connectTimeoutMs = 1000;

        ImageLimits limits = ImageBudget.of(section, LOG);

        assertEquals(64 * 1024, limits.maxBytes());
        assertEquals(128, limits.maxSize());
        assertEquals(32, limits.maxHandles());
        assertEquals(1000, limits.connectTimeoutMs());
    }

    @Test
    @DisplayName("поднять потолок настройка не может")
    void settingCannotRaiseTheCeiling() {
        ImagesSection section = new ImagesSection();
        section.maxBytes = ImageLimits.MAX_BYTES * 4;
        section.maxSourcePixels = Integer.MAX_VALUE;
        section.maxSize = 4096;
        section.maxHandles = 100000;
        section.readTimeoutMs = 600000;

        ImageLimits limits = ImageBudget.of(section, LOG);

        assertEquals(ImageLimits.MAX_BYTES, limits.maxBytes());
        assertEquals(ImageLimits.MAX_SOURCE_PIXELS, limits.maxSourcePixels());
        assertEquals(ImageLimits.MAX_SIZE, limits.maxSize());
        assertEquals(ImageLimits.MAX_HANDLES, limits.maxHandles());
        assertEquals(ImageLimits.READ_TIMEOUT_MS, limits.readTimeoutMs());
    }

    @Test
    @DisplayName("значение меньше единицы считается незаданным")
    void valueBelowOneReadsAsUnset() {
        ImagesSection section = new ImagesSection();
        section.maxBytes = 0;
        section.maxSize = -1;

        ImageLimits limits = ImageBudget.of(section, LOG);

        assertEquals(ImageLimits.MAX_BYTES, limits.maxBytes());
        assertEquals(ImageLimits.MAX_SIZE, limits.maxSize());
    }

    @Test
    @DisplayName("бюджет диска опускается потолком, но не поднимается")
    void diskBudgetFollowsTheCeiling() {
        ImagesSection section = new ImagesSection();
        section.maxDiskCacheBytes = 1024 * 1024;

        assertEquals(
            1024 * 1024,
            ImageBudget.of(section, LOG)
                .maxDiskCacheBytes());

        section.maxDiskCacheBytes = ImageLimits.MAX_DISK_CACHE_BYTES * 4;

        assertEquals(
            ImageLimits.MAX_DISK_CACHE_BYTES,
            ImageBudget.of(section, LOG)
                .maxDiskCacheBytes());
    }

    @Test
    @DisplayName("флаг приватных сетей и список хостов переходят как написаны")
    void flagAndHostsPassThrough() {
        ImagesSection section = new ImagesSection();
        section.blockPrivateNetworks = false;
        section.allowedHosts.add(".example.com");

        ImageLimits limits = ImageBudget.of(section, LOG);

        assertFalse(limits.blockPrivateNetworks());
        assertEquals(Collections.singletonList(".example.com"), limits.allowedHosts());
    }

    @Test
    @DisplayName("список хостов из пределов менять нельзя")
    void hostsAreUnmodifiable() {
        ImageLimits limits = ImageLimits.factory();

        assertThrows(
            UnsupportedOperationException.class,
            () -> limits.allowedHosts()
                .add(".example.com"));
    }
}
