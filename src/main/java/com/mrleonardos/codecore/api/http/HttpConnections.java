package com.mrleonardos.codecore.api.http;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

import com.mrleonardos.codecore.CoreConstants;

/**
 * Чтение ответа по http с политикой адресов.
 *
 * <p>
 * Редиректы следуются вручную: готовое следование ходит куда угодно без проверки, и чужой адрес
 * превращался бы в дверь во внутреннюю сеть. Здесь каждый переход проходит поданную политику, а число
 * переходов и объём ответа ограничены.
 *
 * <p>
 * Заявленная в заголовке длина ничего не гарантирует: поток может не кончаться, поэтому прочитанное
 * считается самому и чтение обрывается по превышении предела.
 */
public final class HttpConnections {

    /** Соединение по умолчанию ждёт столько, миллисекунды. */
    public static final int CONNECT_TIMEOUT_MS = 5000;

    /** Данные по умолчанию ждут столько, миллисекунды. */
    public static final int READ_TIMEOUT_MS = 10000;

    private static final int MAX_REDIRECTS = 5;
    private static final int READ_BUFFER = 8192;
    private static final String USER_AGENT_HEADER = "User-Agent";
    private static final String ACCEPT_HEADER = "Accept";
    private static final String LOCATION_HEADER = "Location";

    private HttpConnections() {}

    /** Прочитать ответ с ожиданием по умолчанию. */
    public static byte[] read(String address, HostPolicy policy, int maxBytes, String accept) throws IOException {
        return read(address, policy, maxBytes, accept, CONNECT_TIMEOUT_MS, READ_TIMEOUT_MS);
    }

    /**
     * Прочитать ответ целиком.
     *
     * @throws IOException если ответ не сошёлся по статусу, объёму или числу переходов
     */
    public static byte[] read(String address, HostPolicy policy, int maxBytes, String accept, int connectTimeoutMs,
        int readTimeoutMs) throws IOException {
        URL current = new URL(address);
        for (int redirect = 0; redirect <= MAX_REDIRECTS; redirect++) {
            HttpURLConnection connection = open(current, policy, connectTimeoutMs, readTimeoutMs);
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
                if (status != HttpURLConnection.HTTP_OK) {
                    throw new IOException("Unexpected response " + status + " from " + current.getHost());
                }
                long declared = connection.getContentLengthLong();
                if (declared > maxBytes) {
                    throw new IOException("Response from " + current.getHost() + " declares " + declared + " bytes");
                }
                try (InputStream stream = connection.getInputStream()) {
                    byte[] body = readAll(stream, maxBytes, current.toString());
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

    private static HttpURLConnection open(URL url, HostPolicy policy, int connectTimeoutMs, int readTimeoutMs)
        throws IOException {
        policy.check(url.toString());
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setConnectTimeout(connectTimeoutMs);
        connection.setReadTimeout(readTimeoutMs);
        connection.setRequestProperty(USER_AGENT_HEADER, CoreConstants.MOD_NAME);
        connection.setInstanceFollowRedirects(false);
        return connection;
    }

    private static byte[] readAll(InputStream stream, int limit, String address) throws IOException {
        ByteArrayOutputStream collected = new ByteArrayOutputStream();
        byte[] buffer = new byte[READ_BUFFER];
        int read;
        while ((read = stream.read(buffer)) != -1) {
            if (collected.size() + read > limit) {
                throw new IOException("Response from " + address + " is larger than " + limit + " bytes");
            }
            collected.write(buffer, 0, read);
        }
        return collected.toByteArray();
    }

    private static boolean redirected(int status) {
        return status == HttpURLConnection.HTTP_MOVED_PERM || status == HttpURLConnection.HTTP_MOVED_TEMP
            || status == HttpURLConnection.HTTP_SEE_OTHER
            || status == 307
            || status == 308;
    }
}
