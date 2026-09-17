package com.mrleonardos.codecore.internal.client;

import java.io.IOException;
import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URL;
import java.net.UnknownHostException;
import java.util.List;
import java.util.Locale;

import com.mrleonardos.codecore.api.client.image.ImageLimits;

/**
 * Куда клиент не ходит за картинками.
 *
 * <p>
 * Адрес приходит от сервера или из ответа чужого эндпоинта, и по нему клиент не должен уметь дёрнуть
 * внутреннюю сеть игрока: маршрутизатор, принтер или облачные метаданные. Поэтому приватные адреса
 * отсекаются до соединения, а непустой список хостов оставляет только перечисленные.
 */
public final class HostPolicy {

    private static final String HTTP = "http";
    private static final String HTTPS = "https";

    private HostPolicy() {}

    /**
     * Годится ли адрес для хода из клиента.
     *
     * <p>
     * Проверка и само соединение это два обращения к системе имён, и между ними ответ может смениться.
     * Гарантию даёт только внешний прокси, здесь же окно сужено: java кэширует успешный резолв на
     * {@code networkaddress.cache.ttl} секунд (заводские 30), и соединение обычно видит те же адреса,
     * что уже прошли проверку.
     *
     * @throws IOException если протокол чужой, хост не назван, не проходит список или решается в приватный адрес
     */
    public static void check(String address) throws IOException {
        URL url = new URL(address);
        String protocol = url.getProtocol()
            .toLowerCase(Locale.ROOT);
        if (!protocol.equals(HTTP) && !protocol.equals(HTTPS)) {
            throw new IOException("Unsupported protocol: " + protocol);
        }
        String host = url.getHost();
        if (host == null || host.isEmpty()) {
            throw new IOException("Address has no host: " + address);
        }

        ImageLimits limits = ImageLimits.current();
        if (!hostAllowed(host, limits.allowedHosts())) {
            throw new IOException("Host is not allowed: " + host);
        }
        if (!limits.blockPrivateNetworks()) {
            return;
        }

        InetAddress[] resolved;
        try {
            resolved = InetAddress.getAllByName(host);
        } catch (UnknownHostException unresolved) {
            throw new IOException("Cannot resolve host: " + host, unresolved);
        }
        for (InetAddress candidate : resolved) {
            if (privateAddress(candidate)) {
                throw new IOException("Host resolves to a private address: " + host);
            }
        }
    }

    /** Допускает ли список этот хост: пустой список допускает любые, точка впереди допускает поддомены. */
    public static boolean hostAllowed(String host, List<String> allowed) {
        if (allowed == null || allowed.isEmpty()) {
            return true;
        }
        String lower = withoutTrailingDot(host.toLowerCase(Locale.ROOT));
        for (String entry : allowed) {
            if (entry == null || entry.isEmpty()) {
                continue;
            }
            String candidate = withoutTrailingDot(
                entry.trim()
                    .toLowerCase(Locale.ROOT));
            if (candidate.isEmpty()) {
                continue;
            }
            if (candidate.charAt(0) == '.') {
                if (lower.endsWith(candidate) || lower.equals(candidate.substring(1))) {
                    return true;
                }
            } else if (lower.equals(candidate)) {
                return true;
            }
        }
        return false;
    }

    private static String withoutTrailingDot(String host) {
        return host.endsWith(".") ? host.substring(0, host.length() - 1) : host;
    }

    /** Приватный ли адрес: локальные, служебные и зарезервированные диапазоны IPv4 и IPv6. */
    public static boolean privateAddress(InetAddress address) {
        if (address.isAnyLocalAddress() || address.isLoopbackAddress()
            || address.isLinkLocalAddress()
            || address.isSiteLocalAddress()
            || address.isMulticastAddress()) {
            return true;
        }
        byte[] bytes = address.getAddress();
        if (address instanceof Inet4Address) {
            int first = bytes[0] & 0xFF;
            int second = bytes[1] & 0xFF;
            if (first == 100 && second >= 64 && second <= 127) {
                return true;
            }
            if (first == 192 && second == 0 && (bytes[2] & 0xFF) == 0) {
                return true;
            }
            if (first == 198 && (second & 0xFE) == 18) {
                return true;
            }
            return first == 0 || (first & 0xF0) == 0xF0;
        }
        if (address instanceof Inet6Address) {
            if ((bytes[0] & 0xFE) == 0xFC) {
                return true;
            }
            if ((bytes[0] & 0xFF) == 0x00 && (bytes[1] & 0xFF) == 0x64
                && (bytes[2] & 0xFF) == 0xFF
                && (bytes[3] & 0xFF) == 0x9B) {
                return true;
            }
            return (bytes[0] & 0xFF) == 0x20 && (bytes[1] & 0xFF) == 0x02;
        }
        return false;
    }
}
