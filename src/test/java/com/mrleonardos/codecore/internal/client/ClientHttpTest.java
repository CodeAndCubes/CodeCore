package com.mrleonardos.codecore.internal.client;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Collections;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.mrleonardos.codecore.api.client.image.ImageLimits;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

class ClientHttpTest {

    private static final byte[] BODY = "avatar bytes".getBytes(StandardCharsets.UTF_8);
    private static final int MAX_BYTES = 64 * 1024;

    private HttpServer server;
    private ImageLimits saved;

    @BeforeEach
    void startServer() throws IOException {
        saved = ImageLimits.current();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/ok", exchange -> respond(exchange, BODY));
        server.start();
        installLimits(false);
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
        ImageLimits.install(saved);
    }

    @Test
    @DisplayName("пределы секции становятся политикой: открытая читает")
    void openLimitsRead() throws IOException {
        assertArrayEquals(BODY, ClientHttp.read(root() + "/ok", MAX_BYTES, "image/*"));
    }

    @Test
    @DisplayName("пределы секции становятся политикой: строгая не ходит в приватную сеть")
    void strictLimitsRefusePrivate() {
        installLimits(true);

        assertThrows(IOException.class, () -> ClientHttp.read(root() + "/ok", MAX_BYTES, "image/*"));
    }

    private void installLimits(boolean blockPrivateNetworks) {
        ImageLimits factory = ImageLimits.factory();
        ImageLimits.install(
            new ImageLimits(
                factory.maxBytes(),
                factory.maxSourcePixels(),
                factory.maxSize(),
                factory.maxHandles(),
                2000,
                2000,
                factory.maxDiskCacheBytes(),
                blockPrivateNetworks,
                Collections.<String>emptyList()));
    }

    private String root() {
        return "http://127.0.0.1:" + server.getAddress()
            .getPort();
    }

    private static void respond(HttpExchange exchange, byte[] body) throws IOException {
        exchange.sendResponseHeaders(200, body.length);
        try (OutputStream stream = exchange.getResponseBody()) {
            stream.write(body);
        }
    }
}
