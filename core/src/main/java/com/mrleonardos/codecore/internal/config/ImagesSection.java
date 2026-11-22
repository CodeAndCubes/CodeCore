package com.mrleonardos.codecore.internal.config;

import java.util.ArrayList;
import java.util.List;

import com.mrleonardos.codecore.api.client.image.ImageLimits;
import com.mrleonardos.codecore.api.config.Comment;

/**
 * Секция {@code [images]}: пределы загрузки картинок.
 *
 * <p>
 * Заводские значения совпадают с потолками безопасности из {@link ImageLimits}, и правка файла может
 * только опустить их. Числа читаются как константы времени компиляции, поэтому серверная сборка эту
 * секцию пишет так же, как клиентская, а сам клиентский класс в неё не попадает. Список хостов и флаг
 * приватных сетей объявлены литералами по той же причине: на них ссылаться из серверной сборки нечем.
 */
@Comment("Картинки: аватары и превью ссылок. Значения только опускают заводские потолки, поднять их нельзя.")
public final class ImagesSection {

    @Comment("Больше этого объёма картинка не читается.")
    public int maxBytes = ImageLimits.MAX_BYTES;

    @Comment("Больше этого числа пикселей исходник не декодируется.")
    public int maxSourcePixels = ImageLimits.MAX_SOURCE_PIXELS;

    @Comment("Сторона готовой картинки в пикселях.")
    public int maxSize = ImageLimits.MAX_SIZE;

    @Comment("Сколько картинок держать в памяти клиента.")
    public int maxHandles = ImageLimits.MAX_HANDLES;

    @Comment("Сколько ждать соединения при загрузке картинки, миллисекунды.")
    public int connectTimeoutMs = ImageLimits.CONNECT_TIMEOUT_MS;

    @Comment("Сколько ждать данных от отвечающего сервера, миллисекунды.")
    public int readTimeoutMs = ImageLimits.READ_TIMEOUT_MS;

    @Comment("Сколько места кэш готовых картинок занимает на диске, байты.")
    public int maxDiskCacheBytes = ImageLimits.MAX_DISK_CACHE_BYTES;

    @Comment({ "Не ходить за картинками в приватные сети: адрес приходит со стороны, и чужой сервер не должен шарить",
        "по внутренней сети игрока." })
    public boolean blockPrivateNetworks = true;

    @Comment({ "Пустой список допускает любой хост. Запись без точки допускает точное имя, с точкой впереди",
        "и поддомены: .example.com открывает example.com и img.example.com." })
    public List<String> allowedHosts = new ArrayList<>();
}
