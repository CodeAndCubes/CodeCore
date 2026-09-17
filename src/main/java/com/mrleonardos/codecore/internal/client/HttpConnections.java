package com.mrleonardos.codecore.internal.client;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

import com.mrleonardos.codecore.CoreConstants;
import com.mrleonardos.codecore.api.client.image.ImageLimits;

/**
 * Открытие http-соединений для клиента: проверка адреса, таймауты и имя мода одним местом.
 *
 * <p>
 * Загрузка картинок и запрос эндпоинта аватаров настраивают соединение одинаково, и разъехаться этим
 * настройкам нельзя: потолки ожидания читаются из одной секции настроек, а адрес проходит один и тот же
 * фильтр.
 */
public final class HttpConnections {

    private static final int HTTP_OK = 200;
    private static final int MAX_REDIRECTS = 5;
    private static final String USER_AGENT_HEADER = "User-Agent";
    private static final String ACCEPT_HEADER = "Accept";
    private static final String LOCATION_HEADER = "Location";

    private HttpConnections() {}

    private static HttpURLConnection open(String address) throws IOException {
        HostPolicy.check(address);
        ImageLimits limits = ImageLimits.current();
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        connection.setConnectTimeout(limits.connectTimeoutMs());
        connection.setReadTimeout(limits.readTimeoutMs());
        connection.setRequestProperty(USER_AGENT_HEADER, CoreConstants.MOD_NAME);
        connection.setInstanceFollowRedirects(false);
        return connection;
    }

    /**
     * Прочитать ответ целиком, следуя редиректам вручную.
     *
     * <p>
     * Готовое следование запрещено: оно ходит куда угодно без проверки, и адрес картинки превращался бы
     * в дверь во внутреннюю сеть игрока. Здесь каждый хоп проходит фильтр, а число переходов ограничено.
     *
     * @throws IOException если ответ не сошёлся по статусу, объёму или числу переходов
     */
    public static byte[] read(String address, int maxBytes, String accept) throws IOException {
        URL current = new URL(address);
        for (int redirect = 0; redirect <= MAX_REDIRECTS; redirect++) {
            HttpURLConnection connection = open(current.toString());
            if (accept != null) {
                connection.setRequestProperty(ACCEPT_HEADER, accept);
            }
            try {
                int status = connection.getResponseCode();
                if (redirected(status)) {
                    String location = connection.getHeaderField(LOCATION_HEADER);
                    if (location == null || location.isEmpty()) {
                        throw new IOException("Redirect without a location from " + current.getHost());
                    }
                    current = new URL(current, location);
                    continue;
                }
                if (status != HTTP_OK) {
                    throw new IOException("Unexpected response " + status + " from " + current.getHost());
                }
                long declared = connection.getContentLengthLong();
                if (declared > maxBytes) {
                    throw new IOException("Response from " + current.getHost() + " declares " + declared + " bytes");
                }
                try (InputStream stream = connection.getInputStream()) {
                    byte[] body = LimitedStream.readAll(stream, maxBytes, current.toString());
                    if (body.length == 0) {
                        throw new IOException("Empty response from " + current.getHost());
                    }
                    return body;
                }
            } finally {
                connection.disconnect();
            }
        }
        throw new IOException("More than " + MAX_REDIRECTS + " redirects from " + address);
    }

    private static boolean redirected(int status) {
        return status == HttpURLConnection.HTTP_MOVED_PERM || status == HttpURLConnection.HTTP_MOVED_TEMP
            || status == HttpURLConnection.HTTP_SEE_OTHER
            || status == 307
            || status == 308;
    }
}
