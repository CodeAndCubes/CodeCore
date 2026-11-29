package com.mrleonardos.codecore.internal.asset;

import com.mrleonardos.codecore.api.config.Comment;

@Comment({ "Файлы, которые моды раздают с сервера клиентам: картины, модели, текстуры.",
    "Клиент скачивает файл, только когда он понадобился, и хранит его в кэше по хэшу." })
public final class AssetsSection {

    public static final int MIN_CHUNK_BYTES = 1024;
    public static final int MAX_CHUNK_BYTES = 30_000;
    public static final int MIN_CHUNKS_PER_TICK = 1;
    public static final int MAX_CHUNKS_PER_TICK = 32;
    public static final int MIN_TRANSFERS = 1;
    public static final int MAX_TRANSFERS = 8;
    public static final int MIN_REQUESTS_PER_MINUTE = 1;
    public static final int MAX_REQUESTS_PER_MINUTE = 6000;
    public static final int MIN_CACHE_MEGABYTES = 16;
    public static final int MAX_CACHE_MEGABYTES = 16_384;
    public static final int MIN_TIMEOUT_SECONDS = 5;
    public static final int MAX_TIMEOUT_SECONDS = 600;

    private static final long MEGABYTE = 1024L * 1024L;

    @Comment({ "Размер одного пакета с куском файла в байтах.",
        "Выше тридцати тысяч не поднимается: столько выдерживает канал клиента 1.7.10." })
    public int chunkBytes = 24_576;

    @Comment("Сколько кусков одному игроку уходит за тик сервера.")
    public int chunksPerTickPerPlayer = 6;

    @Comment("Сколько файлов одному игроку передаётся одновременно. Остальные ждут очереди.")
    public int maxConcurrentTransfersPerPlayer = 6;

    @Comment({ "Сколько запросов файлов от одного игрока сервер принимает в минуту.",
        "Лишние не отклоняются, а ждут следующей минуты." })
    public int requestsPerMinute = 1000;

    @Comment({ "Сколько мегабайт занимает кэш скачанных файлов на клиенте.",
        "Когда больше, уходят файлы, к которым дольше всего не обращались." })
    public int cacheMegabytes = 256;

    @Comment("Через сколько секунд без новых кусков клиент бросает скачивание.")
    public int requestTimeoutSeconds = 60;

    public int chunkBytes() {
        return clamp(chunkBytes, MIN_CHUNK_BYTES, MAX_CHUNK_BYTES);
    }

    public int chunksPerTickPerPlayer() {
        return clamp(chunksPerTickPerPlayer, MIN_CHUNKS_PER_TICK, MAX_CHUNKS_PER_TICK);
    }

    public int maxConcurrentTransfersPerPlayer() {
        return clamp(maxConcurrentTransfersPerPlayer, MIN_TRANSFERS, MAX_TRANSFERS);
    }

    public int requestsPerMinute() {
        return clamp(requestsPerMinute, MIN_REQUESTS_PER_MINUTE, MAX_REQUESTS_PER_MINUTE);
    }

    public long cacheBytes() {
        return clamp(cacheMegabytes, MIN_CACHE_MEGABYTES, MAX_CACHE_MEGABYTES) * MEGABYTE;
    }

    public long requestTimeoutMillis() {
        return clamp(requestTimeoutSeconds, MIN_TIMEOUT_SECONDS, MAX_TIMEOUT_SECONDS) * 1000L;
    }

    private static int clamp(int value, int min, int max) {
        return value < min ? min : (value > max ? max : value);
    }
}
