package com.mrleonardos.codecore.platform.client.image;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ImageMipmapsTest {

    @Test
    @DisplayName("цепочка уменьшается вдвое до пикселя")
    void chainHalvesToASinglePixel() {
        int[][] chain = ImageMipmaps.chain(new int[8 * 8], 8, 8);

        assertEquals(4, chain.length, "8 -> 4 -> 2 -> 1");
        assertEquals(8 * 8, chain[0].length);
        assertEquals(4 * 4, chain[1].length);
        assertEquals(2 * 2, chain[2].length);
        assertEquals(1, chain[3].length);
    }

    @Test
    @DisplayName("нечётные стороны доходят до пикселя без нулей")
    void oddSidesReachASinglePixel() {
        int[][] chain = ImageMipmaps.chain(new int[5 * 3], 5, 3);

        assertEquals(3, chain.length, "5x3 -> 2x1 -> 1x1");
        assertEquals(1, chain[2].length);
    }

    @Test
    @DisplayName("квадрат в один пиксель остаётся одним уровнем")
    void singlePixelStaysSingleLevel() {
        int[][] chain = ImageMipmaps.chain(new int[] { 0xFFFFFFFF }, 1, 1);

        assertEquals(1, chain.length);
    }

    @Test
    @DisplayName("прозрачные соседи не подмешивают цвет в усреднение")
    void transparentNeighboursKeepTheColor() {
        int[] source = { 0x00000000, 0x00000000, 0xFFFFFFFF, 0xFFFFFFFF };

        int[] averaged = ImageMipmaps.downscale(source, 2, 2, 1, 1);

        int argb = averaged[0];
        assertEquals(255, (argb >>> 16) & 0xFF, "красный без примеси прозрачного чёрного");
        assertEquals(255, (argb >>> 8) & 0xFF, "зелёный без примеси");
        assertEquals(255, argb & 0xFF, "синий без примеси");
        assertEquals(127, (argb >>> 24) & 0xFF, "альфа это доля непрозрачных пикселей");
    }

    @Test
    @DisplayName("размер уровня считается из базовой стороны сдвигом")
    void levelSizesComeFromShifts() {
        assertEquals(5, ImageMipmaps.width(0, 5));
        assertEquals(2, ImageMipmaps.width(1, 5));
        assertEquals(1, ImageMipmaps.width(2, 5));
        assertEquals(1, ImageMipmaps.width(9, 1));
        assertEquals(1, ImageMipmaps.height(9, 3));
    }
}
