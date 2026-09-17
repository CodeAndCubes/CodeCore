package com.mrleonardos.codecore.api.http;

import java.io.IOException;
import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URL;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Куда не ходить за ответом.
 *
 * <p>
 * Адрес приходит со стороны: от сервера, из конфига, из ответа чужого эндпоинта. И по нему не должно
 * получаться дёрнуть внутреннюю сеть: маршрутизатор, принтер или облачные метаданные. Поэтому приватные
 * адреса отсекаются до соединения, а непустой список хостов оставляет только перечисленные.
 *
 * <p>
 * Политика это значение: своя для каждого источника адресов, без общей на весь мод.
 */
public final class HostPolicy {

    private static final String HTTP = "http";
    private static final String HTTPS = "https";

    private final boolean blockPrivateNetworks;
    private final List<String> allowedHosts;

    private HostPolicy(boolean blockPrivateNetworks, List<String> allowedHosts) {
        this.blockPrivateNetworks = blockPrivateNetworks;
        this.allowedHosts = allowedHosts;
    }

    /**
     * Политика со своим списком хостов: пустой список допускает любые.
     *
     * @param blockPrivateNetworks не ходить в приватные сети
     * @param allowedHosts         точные имена или записи с точкой впереди для поддоменов
     */
    public static HostPolicy of(boolean blockPrivateNetworks, List<String> allowedHosts) {
        List<String> hosts = new ArrayList<>();
        if (allowedHosts != null) {
            for (String entry : allowedHosts) {
                if (entry != null && !entry.isEmpty()) {
                    hosts.add(
                        entry.trim()
                            .toLowerCase(Locale.ROOT));
                }
            }
        }
        return new HostPolicy(blockPrivateNetworks, Collections.unmodifiableList(hosts));
    }

    /**
     * Годится ли адрес для хода.
     *
     * <p>
     * Проверка и само соединение это два обращения к системе имён, и между ними ответ может смениться.
     * Гарантию даёт только внешний прокси, здесь же окно сужено: java кэширует успешный резолв на
     * {@code networkaddress.cache.ttl} секунд (заводские 30), и соединение обычно видит те же адреса,
     * что уже прошли проверку.
     *
     * @throws IOException если протокол чужой, хост не назван, не проходит список или решается в приватный адрес
     */
    public void check(String address) throws IOException {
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
        if (!hostAllowed(host)) {
            throw new IOException("Host is not allowed: " + host);
        }
        if (!blockPrivateNetworks) {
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

    /** Допускает ли политика этот хост: точка впереди записи допускает поддомены, хвостовая точка имени не мешает. */
    public boolean hostAllowed(String host) {
        if (allowedHosts.isEmpty()) {
            return true;
        }
        String lower = withoutTrailingDot(host.toLowerCase(Locale.ROOT));
        for (String entry : allowedHosts) {
            if (entry.charAt(0) == '.') {
                String candidate = withoutTrailingDot(entry);
                if (lower.endsWith(candidate) || lower.equals(candidate.substring(1))) {
                    return true;
                }
            } else if (lower.equals(withoutTrailingDot(entry))) {
                return true;
            }
        }
        return false;
    }

    /** Приватный ли адрес: локальные, служебные, зарезервированные и транслированные диапазоны IPv4 и IPv6. */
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

    private static String withoutTrailingDot(String host) {
        return host.endsWith(".") ? host.substring(0, host.length() - 1) : host;
    }
}
