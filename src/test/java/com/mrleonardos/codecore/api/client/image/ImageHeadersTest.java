package com.mrleonardos.codecore.api.client.image;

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
    @DisplayName("заголовок png называет формат и размеры")
    void pngHeaderIsRead() throws IOException {
        ImageHeaders.Header header = ImageHeaders.read(png(8, 5));

        assertEquals(ImageHeaders.Format.PNG, header.format());
        assertEquals(8, header.width());
        assertEquals(5, header.height());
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
    @DisplayName("заголовок jpeg называет формат и размеры")
    void jpegHeaderIsRead() throws IOException {
        ImageHeaders.Header header = ImageHeaders.read(bytes("/sample.jpg"));

        assertEquals(ImageHeaders.Format.JPEG, header.format());
        assertEquals(300, header.width());
        assertEquals(200, header.height());
    }

    @Test
    @DisplayName("jpeg без кадра не проходит")
    void brokenJpegIsRejected() {
        assertThrows(
            IOException.class,
            () -> ImageHeaders.read(new byte[] { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 2, 0, 0, 0 }));
    }

    @Test
    @DisplayName("заголовок gif называет формат и размеры")
    void gifHeaderIsRead() throws IOException {
        byte[] bytes = { 'G', 'I', 'F', '8', '9', 'a', 4, 0, 2, 0, 0 };

        ImageHeaders.Header header = ImageHeaders.read(bytes);

        assertEquals(ImageHeaders.Format.GIF, header.format());
        assertEquals(4, header.width());
        assertEquals(2, header.height());
    }

    @Test
    @DisplayName("gif с нулевой стороной не проходит")
    void brokenGifIsRejected() {
        byte[] bytes = { 'G', 'I', 'F', '8', '9', 'a', 0, 0, 2, 0, 0 };

        assertThrows(IOException.class, () -> ImageHeaders.read(bytes));
    }

    @Test
    @DisplayName("gif признаётся только по полной подписи 87a или 89a")
    void gifNeedsTheFullSignature() throws IOException {
        assertNull(ImageHeaders.read(new byte[] { 'G', 'I', 'F', '8', '0', 'a', 4, 0, 2, 0, 0 }), "чужая версия");
        assertNull(ImageHeaders.read(new byte[] { 'G', 'I', 'F', '8', '9', 'b', 4, 0, 2, 0, 0 }), "чужая буква");
        assertNull(ImageHeaders.read(new byte[] { 'G', 'I', 'F', '9', '9', 'a', 4, 0, 2, 0, 0 }), "чужая цифра");
        assertNull(ImageHeaders.read(new byte[] { 'G', 'I', 'F', '9', '7', 'a', 4, 0, 2, 0, 0 }), "gif9 не бывает");
    }

    @Test
    @DisplayName("чужая магия остаётся нераспознанной и уходит ридеру")
    void unknownMagicStaysUnrecognized() throws IOException {
        assertNull(ImageHeaders.read(bytes("/sample.webp")), "webp распознаёт ридер");
        assertNull(ImageHeaders.read(new byte[] { 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12 }), "мусор");
        assertNull(ImageHeaders.read(Arrays.copyOf(png(8, 8), 3)), "обрезанный png не считается png");
    }

    private static byte[] png(int width, int height) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(image, "png", png);
        return png.toByteArray();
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
