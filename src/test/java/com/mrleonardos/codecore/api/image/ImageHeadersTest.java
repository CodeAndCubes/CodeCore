package com.mrleonardos.codecore.api.image;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ImageHeadersTest {

    @Test
    @DisplayName("заголовок png называет формат и размеры, кадр всегда один")
    void pngHeaderIsRead() throws IOException {
        ImageHeaders.Header header = ImageHeaders.read(png(8, 5));

        assertEquals(ImageHeaders.Format.PNG, header.format());
        assertEquals(8, header.width());
        assertEquals(5, header.height());
        assertEquals(1, header.frameCount());
    }

    @Test
    @DisplayName("png без IHDR сразу после подписи не проходит")
    void brokenPngIsRejected() {
        byte[] bytes = new byte[32];
        bytes[0] = (byte) 0x89;
        bytes[1] = 'P';
        bytes[2] = 'N';
        bytes[3] = 'G';

        assertThrows(IOException.class, () -> ImageHeaders.read(bytes));
    }

    @Test
    @DisplayName("заголовок jpeg называет формат и размеры, кадр всегда один")
    void jpegHeaderIsRead() throws IOException {
        ImageHeaders.Header header = ImageHeaders.read(bytes("/sample.jpg"));

        assertEquals(ImageHeaders.Format.JPEG, header.format());
        assertEquals(300, header.width());
        assertEquals(200, header.height());
        assertEquals(1, header.frameCount());
    }

    @Test
    @DisplayName("jpeg без кадра не проходит")
    void brokenJpegIsRejected() {
        assertThrows(
            IOException.class,
            () -> ImageHeaders.read(new byte[] { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 2, 0, 0, 0 }));
    }

    @Test
    @DisplayName("заголовок gif называет формат, размеры и кадры")
    void gifHeaderIsRead() throws IOException {
        ImageHeaders.Header header = ImageHeaders.read(gif(4, 2, frame()));

        assertEquals(ImageHeaders.Format.GIF, header.format());
        assertEquals(4, header.width());
        assertEquals(2, header.height());
        assertEquals(1, header.frameCount());
    }

    @Test
    @DisplayName("кадры gif считаются до признака конца")
    void gifFramesAreCounted() throws IOException {
        assertEquals(
            3,
            ImageHeaders.read(gif(4, 2, frame(), frame(), frame()))
                .frameCount());
        assertEquals(
            2,
            ImageHeaders.read(gif(4, 2, extension(), frame(), frame()))
                .frameCount(),
            "расширение кадром не считается");
    }

    @Test
    @DisplayName("gif с нулевой стороной не проходит")
    void brokenGifIsRejected() {
        assertThrows(IOException.class, () -> ImageHeaders.read(gif(0, 2, frame())));
    }

    @Test
    @DisplayName("gif без кадров не проходит")
    void gifWithoutFramesIsRejected() {
        assertThrows(IOException.class, () -> ImageHeaders.read(gif(4, 2)), "только заголовок");
        assertThrows(
            IOException.class,
            () -> ImageHeaders.read(concat(gifHeader(4, 2), new byte[] { GIF_IMAGE })),
            "обрыв на дескрипторе");
    }

    @Test
    @DisplayName("обрыв данных после целого кадра оставляет насчитанное")
    void truncatedGifKeepsCountedFrames() throws IOException {
        byte[] whole = concat(gifHeader(4, 2), frame(), frame());

        ImageHeaders.Header header = ImageHeaders.read(whole);

        assertEquals(2, header.frameCount(), "второй кадр цел, признака конца нет");
    }

    @Test
    @DisplayName("обход блоков обрывается лимитом и не зацикливается")
    void blockLimitStopsTheWalk() throws IOException {
        byte[] endless = new byte[ImageHeaders.MAX_BLOCKS * 3 + 64];
        int offset = put(0, endless, gifHeader(4, 2));
        offset = put(offset, endless, frame());
        for (int block = 0; block <= ImageHeaders.MAX_BLOCKS; block++) {
            offset = put(offset, endless, extension());
        }
        byte[] hostile = java.util.Arrays.copyOf(endless, offset);

        ImageHeaders.Header header = ImageHeaders.read(hostile);

        assertEquals(1, header.frameCount(), "лимит остановил обход, насчитанное осталось");
    }

    @Test
    @DisplayName("gif признаётся только по полной подписи 87a или 89a")
    void gifNeedsTheFullSignature() throws IOException {
        assertNull(ImageHeaders.read(signature('8', '0', 'a')), "чужая версия");
        assertNull(ImageHeaders.read(signature('8', '9', 'b')), "чужая буква");
        assertNull(ImageHeaders.read(signature('9', '9', 'a')), "чужая цифра");
    }

    @Test
    @DisplayName("чужая магия остаётся нераспознанной и уходит ридеру")
    void unknownMagicStaysUnrecognized() throws IOException {
        assertNull(ImageHeaders.read(bytes("/sample.webp")), "webp распознаёт ридер");
        assertNull(ImageHeaders.read(new byte[] { 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12 }), "мусор");
        assertNull(ImageHeaders.read(Arrays.copyOf(png(8, 8), 3)), "обрезанный png не считается png");
    }

    private static final int GIF_IMAGE = 0x2C;

    private static byte[] png(int width, int height) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(image, "png", png);
        return png.toByteArray();
    }

    private static byte[] gif(int width, int height, byte[]... blocks) {
        byte[] whole = concat(gifHeader(width, height), concat(blocks));
        byte[] withTrailer = java.util.Arrays.copyOf(whole, whole.length + 1);
        withTrailer[whole.length] = 0x3B;
        return withTrailer;
    }

    private static byte[] gifHeader(int width, int height) {
        return new byte[] { 'G', 'I', 'F', '8', '9', 'a', (byte) width, (byte) (width >>> 8), (byte) height,
            (byte) (height >>> 8), 0, 0, 0 };
    }

    private static byte[] signature(char digit, char version, char suffix) {
        byte[] bytes = gifHeader(4, 2);
        bytes[3] = (byte) digit;
        bytes[4] = (byte) version;
        bytes[5] = (byte) suffix;
        return bytes;
    }

    private static byte[] frame() {
        return new byte[] { GIF_IMAGE, 0, 0, 0, 0, 1, 0, 1, 0, 0, 2, 1, 'A', 0 };
    }

    private static byte[] extension() {
        return new byte[] { 0x21, (byte) 0xF9, 0 };
    }

    private static byte[] concat(byte[]... parts) {
        int length = 0;
        for (byte[] part : parts) {
            length += part.length;
        }
        byte[] whole = new byte[length];
        int offset = 0;
        for (byte[] part : parts) {
            System.arraycopy(part, 0, whole, offset, part.length);
            offset += part.length;
        }
        return whole;
    }

    private static int put(int offset, byte[] target, byte[] part) {
        System.arraycopy(part, 0, target, offset, part.length);
        return offset + part.length;
    }

    private static byte[] bytes(String resource) throws IOException {
        try (InputStream stream = ImageHeadersTest.class.getResourceAsStream(resource)) {
            ByteArrayOutputStream collected = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int read;
            while ((read = stream.read(buffer)) != -1) {
                collected.write(buffer, 0, read);
            }
            return collected.toByteArray();
        }
    }
}
