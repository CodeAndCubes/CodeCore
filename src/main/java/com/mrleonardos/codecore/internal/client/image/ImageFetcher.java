package com.mrleonardos.codecore.internal.client.image;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import com.mrleonardos.codecore.api.client.image.ImageLimits;
import com.mrleonardos.codecore.api.client.image.ImageSource;
import com.mrleonardos.codecore.internal.client.HttpConnections;

/**
 * Достаёт байты картинки: из сети или с диска.
 *
 * <p>
 * Сетевой путь идёт через общий конвейер соединений: адрес проверяется фильтром, редиректы следуют
 * вручную и с потолком, а чтение обрывается, как только превышен предел объёма. Заявленная в заголовке
 * длина ничего не гарантирует, и бесконечный ответ иначе съел бы память клиента.
 */
final class ImageFetcher {

    private static final String ACCEPT = "image/*";

    private ImageFetcher() {}

    static byte[] fetch(ImageSource source) throws IOException {
        return source.remote() ? download(source.value()) : read(Paths.get(source.value()));
    }

    private static byte[] download(String address) throws IOException {
        return HttpConnections.read(
            address,
            ImageLimits.current()
                .maxBytes(),
            ACCEPT);
    }

    private static byte[] read(Path path) throws IOException {
        int maxBytes = ImageLimits.current()
            .maxBytes();
        if (!Files.isRegularFile(path)) {
            throw new IOException("No image file at " + path);
        }
        if (Files.size(path) > maxBytes) {
            throw new IOException("Image file " + path + " is larger than " + maxBytes + " bytes");
        }
        return Files.readAllBytes(path);
    }
}
