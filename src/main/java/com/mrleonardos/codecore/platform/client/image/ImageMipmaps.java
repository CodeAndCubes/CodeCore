package com.mrleonardos.codecore.platform.client.image;

import java.util.ArrayList;
import java.util.List;

/**
 * Цепочка мипмапов из пикселей картинки.
 *
 * <p>
 * Усреднение взвешено по альфе: соседний пиксель с нулевой прозрачностью не подмешивает свой цвет в
 * результат, иначе полупрозрачный край картинки покрывался тёмным ореолом уже на первом уровне.
 * Уменьшение идёт вдвое до стороны в один пиксель, поэтому текстуру можно рисовать мельче без
 * мерцания и шума.
 */
public final class ImageMipmaps {

    private ImageMipmaps() {}

    /** Уровни цепочки от исходного до {@code 1×1}: {@code levels[0]} это сами пиксели. */
    public static int[][] chain(int[] pixels, int width, int height) {
        List<int[]> levels = new ArrayList<>();
        levels.add(pixels);
        int[] current = pixels;
        int currentWidth = width;
        int currentHeight = height;
        while (currentWidth > 1 || currentHeight > 1) {
            int nextWidth = Math.max(1, currentWidth / 2);
            int nextHeight = Math.max(1, currentHeight / 2);
            current = downscale(current, currentWidth, currentHeight, nextWidth, nextHeight);
            levels.add(current);
            currentWidth = nextWidth;
            currentHeight = nextHeight;
        }
        return levels.toArray(new int[0][]);
    }

    /** Ширина уровня цепочки. */
    public static int width(int level, int baseWidth) {
        return Math.max(1, baseWidth >> level);
    }

    /** Высота уровня цепочки. */
    public static int height(int level, int baseHeight) {
        return Math.max(1, baseHeight >> level);
    }

    /** Уменьшить картинку, усредняя цвет с весом альфы каждого исходного пикселя. */
    public static int[] downscale(int[] source, int width, int height, int targetWidth, int targetHeight) {
        int[] target = new int[targetWidth * targetHeight];
        for (int y = 0; y < targetHeight; y++) {
            int fromY = y * height / targetHeight;
            int toY = Math.max(fromY + 1, (y + 1) * height / targetHeight);
            for (int x = 0; x < targetWidth; x++) {
                int fromX = x * width / targetWidth;
                int toX = Math.max(fromX + 1, (x + 1) * width / targetWidth);
                long alphaSum = 0L;
                long redSum = 0L;
                long greenSum = 0L;
                long blueSum = 0L;
                int samples = 0;
                for (int sourceY = fromY; sourceY < toY; sourceY++) {
                    int rowOffset = sourceY * width;
                    for (int sourceX = fromX; sourceX < toX; sourceX++) {
                        int argb = source[rowOffset + sourceX];
                        int alpha = (argb >>> 24) & 0xFF;
                        alphaSum += alpha;
                        redSum += (long) ((argb >>> 16) & 0xFF) * alpha;
                        greenSum += (long) ((argb >>> 8) & 0xFF) * alpha;
                        blueSum += (long) (argb & 0xFF) * alpha;
                        samples++;
                    }
                }
                int alpha = samples == 0 ? 0 : (int) (alphaSum / samples);
                int red = alphaSum == 0L ? 0 : (int) (redSum / alphaSum);
                int green = alphaSum == 0L ? 0 : (int) (greenSum / alphaSum);
                int blue = alphaSum == 0L ? 0 : (int) (blueSum / alphaSum);
                target[y * targetWidth + x] = (alpha << 24) | (red << 16) | (green << 8) | blue;
            }
        }
        return target;
    }
}
