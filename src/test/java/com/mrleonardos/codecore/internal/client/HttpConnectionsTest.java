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

class HttpConnectionsTest {

    private static final byte[] BODY = "cached image bytes".getBytes(StandardCharsets.UTF_8);
    private static final int MAX_BYTES = 64 * 1024;

    private HttpServer server;
    private ImageLimits saved;

    @BeforeEach
    void startServer() throws IOException {
        saved = ImageLimits.current();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/ok", exchange -> respond(exchange, 200, BODY));
        server.createContext("/moved", exchange -> {
            exchange.getResponseHeaders()
                .add("Location", "/ok");
            respond(exchange, 302, new byte[0]);
        });
        server.createContext("/far", exchange -> {
            exchange.getResponseHeaders()
                .add("Location", "http://127.0.0.1:" + port() + "/ok");
            respond(exchange, 302, new byte[0]);
        });
        server.createContext("/circle", exchange -> {
            exchange.getResponseHeaders()
                .add("Location", "/circle");
            respond(exchange, 302, new byte[0]);
        });
        server.createContext("/empty", exchange -> respond(exchange, 200, new byte[0]));
        server.createContext("/chunked", exchange -> respondChunked(exchange, BODY));
        server.start();
        ImageLimits.install(
            new ImageLimits(
                ImageLimits.MAX_BYTES,
                ImageLimits.MAX_SOURCE_PIXELS,
                ImageLimits.MAX_SIZE,
                ImageLimits.MAX_HANDLES,
                2000,
                2000,
                ImageLimits.MAX_DISK_CACHE_BYTES,
                false,
                Collections.<String>emptyList()));
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
        ImageLimits.install(saved);
    }

    @Test
    @DisplayName("обычный ответ читается целиком")
    void plainResponseIsRead() throws IOException {
        assertArrayEquals(BODY, HttpConnections.read(root() + "/ok", MAX_BYTES, "image/*"));
    }

    @Test
    @DisplayName("относительный и абсолютный редирект следуются")
    void redirectsAreFollowed() throws IOException {
        assertArrayEquals(BODY, HttpConnections.read(root() + "/moved", MAX_BYTES, null), "относительный");
        assertArrayEquals(BODY, HttpConnections.read(root() + "/far", MAX_BYTES, null), "абсолютный");
    }

    @Test
    @DisplayName("кольцо редиректов обрывается по потолку переходов")
    void redirectLoopIsCut() {
        assertThrows(IOException.class, () -> HttpConnections.read(root() + "/circle", MAX_BYTES, null));
    }

    @Test
    @DisplayName("пустой ответ не проходит за картинку")
    void emptyResponseIsRefused() {
        assertThrows(IOException.class, () -> HttpConnections.read(root() + "/empty", MAX_BYTES, null));
    }

    @Test
    @DisplayName("заявленный объём сверх предела обрывает чтение до первого байта")
    void declaredOversizeIsRefused() {
        assertThrows(IOException.class, () -> HttpConnections.read(root() + "/ok", BODY.length - 1, null));
    }

    @Test
    @DisplayName("объём без заявленной длины меряется по прочитанным байтам")
    void chunkedOversizeIsRefused() {
        assertThrows(IOException.class, () -> HttpConnections.read(root() + "/chunked", BODY.length - 1, null));
    }

    @Test
    @DisplayName("приватная сеть не трогается, пока флаг не снят")
    void privateNetworkStaysClosed() {
        ImageLimits unblocked = ImageLimits.current();
        ImageLimits.install(
            new ImageLimits(
                ImageLimits.MAX_BYTES,
                ImageLimits.MAX_SOURCE_PIXELS,
                ImageLimits.MAX_SIZE,
                ImageLimits.MAX_HANDLES,
                2000,
                2000,
                ImageLimits.MAX_DISK_CACHE_BYTES,
                true,
                Collections.<String>emptyList()));
        try {
            assertThrows(IOException.class, () -> HttpConnections.read(root() + "/ok", MAX_BYTES, null));
        } finally {
            ImageLimits.install(unblocked);
        }
    }

    private String root() {
        return "http://127.0.0.1:" + port();
    }

    private int port() {
        return server.getAddress()
            .getPort();
    }

    private static void respond(HttpExchange exchange, int status, byte[] body) throws IOException {
        exchange.sendResponseHeaders(status, body.length == 0 ? -1 : body.length);
        if (body.length > 0) {
            try (OutputStream stream = exchange.getResponseBody()) {
                stream.write(body);
            }
        } else {
            exchange.close();
        }
    }

    private static void respondChunked(HttpExchange exchange, byte[] body) throws IOException {
        exchange.sendResponseHeaders(200, 0);
        try (OutputStream stream = exchange.getResponseBody()) {
            stream.write(body);
        }
    }
}
