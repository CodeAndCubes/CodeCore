package com.mrleonardos.codecore.platform.client.image;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ProgressiveTextureTest {

    @Test
    @DisplayName("до первой заливки текстура не готова и прогресс нулевой")
    void freshTextureIsNotReady() {
        ProgressiveTexture texture = new ProgressiveTexture(new int[64 * 64], 64, 64, true);

        assertFalse(texture.isReady());
        assertEquals(0.0F, texture.uploadProgress(), 0.0F);
    }

    @Test
    @DisplayName("квадрат в один пиксель тоже ложится в конвейер")
    void singlePixelTextureStarts() {
        ProgressiveTexture texture = new ProgressiveTexture(new int[] { 0xFFFFFFFF }, 1, 1, false);

        assertFalse(texture.isReady());
        assertEquals(0.0F, texture.uploadProgress(), 0.0F);
    }

    @Test
    @DisplayName("подключение до первой заливки отказано")
    void bindBeforeUploadIsRefused() {
        ProgressiveTexture texture = new ProgressiveTexture(new int[16 * 16], 16, 16, true);

        assertThrows(IllegalStateException.class, texture::bind);
    }

    @Test
    @DisplayName("после освобождения заливка и подключение отказаны")
    void disposedTextureRefusesWork() {
        ProgressiveTexture texture = new ProgressiveTexture(new int[16 * 16], 16, 16, true);
        texture.dispose();

        assertThrows(IllegalStateException.class, texture::uploadStep);
        assertThrows(IllegalStateException.class, texture::bind);
    }

    @Test
    @DisplayName("одноуровневая цепочка принимается как есть, новых уровней не строится")
    void singleLevelChainIsAccepted() {
        ProgressiveTexture texture = new ProgressiveTexture(new int[][] { new int[16 * 16] }, 16, 16, false);

        assertFalse(texture.isReady());
        assertEquals(0.0F, texture.uploadProgress(), 0.0F);
    }

    @Test
    @DisplayName("готовая многоуровневая цепочка принимается вместе с половинными уровнями")
    void readyChainIsAccepted() {
        int[][] chain = ImageMipmaps.chain(new int[16 * 16], 16, 16);

        ProgressiveTexture texture = new ProgressiveTexture(chain, 16, 16, true);

        assertFalse(texture.isReady());
    }

    @Test
    @DisplayName("уровень не в свой размер не проходит")
    void mismatchedLevelIsRejected() {
        assertThrows(
            IllegalArgumentException.class,
            () -> new ProgressiveTexture(new int[][] { new int[10] }, 16, 16, false));
    }

    @Test
    @DisplayName("пустая цепочка не проходит")
    void emptyChainIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new ProgressiveTexture(new int[0][], 16, 16, false));
    }
}
