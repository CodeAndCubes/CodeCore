package com.mrleonardos.codecore.api.client.image;

import java.io.IOException;

/**
 * Размеры картинки из самих байтов, до всякого декодирования.
 *
 * <p>
 * Файл в пару сотен килобайт может разворачиваться в сотни мегапикселей, и пиксельный потолок должен
 * срабатывать до того, как декодер займётся данными. png, jpeg и gif читаются прямо из заголовков.
 *
 * <p>
 * Нераспознанная магия не считается ошибкой: она означает формат вне трёх встроенных, например webp
 * или bmp, и {@link #read} возвращает {@code null}. А вот файл, который назвался знакомым форматом,
 * но с битым заголовком, отвергается исключением.
 */
public final class ImageHeaders {

    private static final int PNG_PREFIX = 8;
    private static final int PNG_IHDR = 12;
    private static final int PNG_WIDTH = 16;
    private static final int PNG_HEIGHT = 20;
    private static final int PNG_HEADER = 24;
    private static final int GIF_WIDTH = 6;
    private static final int GIF_HEIGHT = 8;
    private static final int GIF_HEADER = 10;

    private ImageHeaders() {}

    /**
     * Прочитать заголовок.
     *
     * @return формат и размеры или {@code null}, если магия не png, jpeg и gif
     * @throws IOException если файл назвался знакомым форматом, но заголовок битый
     */
    public static Header read(byte[] data) throws IOException {
        if (data.length >= PNG_HEADER && (data[0] & 0xFF) == 0x89
            && data[1] == 'P'
            && data[2] == 'N'
            && data[3] == 'G') {
            return png(data);
        }
        if (data.length >= 2 && (data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xD8) {
            return jpeg(data);
        }
        if (data.length >= GIF_HEADER && data[0] == 'G'
            && data[1] == 'I'
            && data[2] == 'F'
            && data[3] == '8'
            && (data[4] == '7' || data[4] == '9')
            && data[5] == 'a') {
            return gif(data);
        }
        return null;
    }

    /** Прочитанный заголовок: формат и размеры. */
    public static final class Header {

        private final Format format;
        private final int width;
        private final int height;

        private Header(Format format, int width, int height) {
            this.format = format;
            this.width = width;
            this.height = height;
        }

        /** Формат, к которому относится заголовок. */
        public Format format() {
            return format;
        }

        /** Ширина, заявленная в заголовке. */
        public int width() {
            return width;
        }

        /** Высота, заявленная в заголовке. */
        public int height() {
            return height;
        }
    }

    /** Три формата, чьи заголовки читаются из байтов. */
    public enum Format {
        PNG,
        JPEG,
        GIF
    }

    private static Header png(byte[] data) throws IOException {
        if (data.length < PNG_HEADER) {
            throw new IOException("Truncated PNG header");
        }
        int chunkLength = intBigEndian(data, PNG_PREFIX);
        if (chunkLength != 13 || data[PNG_IHDR] != 'I'
            || data[PNG_IHDR + 1] != 'H'
            || data[PNG_IHDR + 2] != 'D'
            || data[PNG_IHDR + 3] != 'R') {
            throw new IOException("PNG does not start with an IHDR chunk");
        }
        return sized(Format.PNG, intBigEndian(data, PNG_WIDTH), intBigEndian(data, PNG_HEIGHT));
    }

    private static Header jpeg(byte[] data) throws IOException {
        int offset = 2;
        while (offset + 3 < data.length) {
            if ((data[offset] & 0xFF) != 0xFF) {
                offset++;
                continue;
            }
            int marker = data[offset + 1] & 0xFF;
            offset += 2;
            if (marker == 0xFF) {
                offset--;
                continue;
            }
            if (marker == 0x01 || (marker >= 0xD0 && marker <= 0xD9)) {
                continue;
            }
            if (offset + 1 >= data.length) {
                break;
            }
            int segmentLength = shortBigEndian(data, offset);
            if (segmentLength < 2 || offset + segmentLength > data.length) {
                throw new IOException("Truncated JPEG segment");
            }
            boolean frameHeader = marker >= 0xC0 && marker <= 0xCF
                && marker != 0xC4
                && marker != 0xC8
                && marker != 0xCC;
            if (frameHeader) {
                if (segmentLength < 7) {
                    throw new IOException("Truncated JPEG frame header");
                }
                return sized(Format.JPEG, shortBigEndian(data, offset + 5), shortBigEndian(data, offset + 3));
            }
            if (marker == 0xDA) {
                break;
            }
            offset += segmentLength;
        }
        throw new IOException("JPEG has no frame header");
    }

    private static Header gif(byte[] data) throws IOException {
        int width = shortLittleEndian(data, GIF_WIDTH);
        int height = shortLittleEndian(data, GIF_HEIGHT);
        return sized(Format.GIF, width, height);
    }

    private static Header sized(Format format, int width, int height) throws IOException {
        if (width <= 0 || height <= 0) {
            throw new IOException("Image reports a non positive size: " + width + "x" + height);
        }
        return new Header(format, width, height);
    }

    private static int intBigEndian(byte[] data, int offset) {
        return ((data[offset] & 0xFF) << 24) | ((data[offset + 1] & 0xFF) << 16)
            | ((data[offset + 2] & 0xFF) << 8)
            | (data[offset + 3] & 0xFF);
    }

    private static int shortBigEndian(byte[] data, int offset) {
        return ((data[offset] & 0xFF) << 8) | (data[offset + 1] & 0xFF);
    }

    private static int shortLittleEndian(byte[] data, int offset) {
        return (data[offset] & 0xFF) | ((data[offset + 1] & 0xFF) << 8);
    }
}
