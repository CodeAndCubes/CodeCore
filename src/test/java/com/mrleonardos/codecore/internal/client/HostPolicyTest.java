package com.mrleonardos.codecore.internal.client;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.InetAddress;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.mrleonardos.codecore.api.client.image.ImageLimits;

class HostPolicyTest {

    @Test
    @DisplayName("локальные и служебные адреса IPv4 приватны")
    void privateIpv4Ranges() throws IOException {
        assertTrue(HostPolicy.privateAddress(InetAddress.getByAddress(bytes(127, 0, 0, 1))), "loopback");
        assertTrue(HostPolicy.privateAddress(InetAddress.getByAddress(bytes(10, 1, 2, 3))), "site local");
        assertTrue(HostPolicy.privateAddress(InetAddress.getByAddress(bytes(192, 168, 1, 1))), "site local");
        assertTrue(HostPolicy.privateAddress(InetAddress.getByAddress(bytes(169, 254, 1, 1))), "link local");
        assertTrue(HostPolicy.privateAddress(InetAddress.getByAddress(bytes(100, 64, 0, 1))), "cgnat");
        assertTrue(HostPolicy.privateAddress(InetAddress.getByAddress(bytes(100, 127, 255, 1))), "cgnat");
        assertTrue(HostPolicy.privateAddress(InetAddress.getByAddress(bytes(192, 0, 0, 5))), "192.0.0.0/24");
        assertTrue(HostPolicy.privateAddress(InetAddress.getByAddress(bytes(0, 1, 2, 3))), "unspecified");
        assertTrue(HostPolicy.privateAddress(InetAddress.getByAddress(bytes(255, 1, 2, 3))), "broadcast");

        assertFalse(HostPolicy.privateAddress(InetAddress.getByAddress(bytes(8, 8, 8, 8))), "public");
        assertFalse(HostPolicy.privateAddress(InetAddress.getByAddress(bytes(1, 1, 1, 1))), "public");
        assertFalse(HostPolicy.privateAddress(InetAddress.getByAddress(bytes(100, 63, 1, 1))), "public до cgnat");
        assertFalse(HostPolicy.privateAddress(InetAddress.getByAddress(bytes(100, 128, 1, 1))), "public после cgnat");
    }

    @Test
    @DisplayName("весь диапазон 240/4 и измерительный 198.18/15 закрыты")
    void reservedAndBenchmarkingRanges() throws IOException {
        assertTrue(HostPolicy.privateAddress(InetAddress.getByAddress(bytes(240, 0, 0, 1))), "начало 240/4");
        assertTrue(HostPolicy.privateAddress(InetAddress.getByAddress(bytes(250, 1, 2, 3))), "середина 240/4");
        assertTrue(HostPolicy.privateAddress(InetAddress.getByAddress(bytes(255, 255, 255, 254))), "конец 240/4");
        assertFalse(HostPolicy.privateAddress(InetAddress.getByAddress(bytes(223, 5, 5, 5))), "public до диапазона");

        assertTrue(HostPolicy.privateAddress(InetAddress.getByAddress(bytes(198, 18, 0, 1))), "198.18");
        assertTrue(HostPolicy.privateAddress(InetAddress.getByAddress(bytes(198, 19, 255, 254))), "198.19");
        assertFalse(HostPolicy.privateAddress(InetAddress.getByAddress(bytes(198, 17, 0, 1))), "198.17 публичный");
        assertFalse(HostPolicy.privateAddress(InetAddress.getByAddress(bytes(198, 20, 0, 1))), "198.20 публичный");
    }

    @Test
    @DisplayName("локальные и уникальные локальные адреса IPv6 приватны")
    void privateIpv6Ranges() throws IOException {
        assertTrue(HostPolicy.privateAddress(InetAddress.getByAddress(new byte[16])), "any local");
        assertTrue(
            HostPolicy.privateAddress(InetAddress.getByAddress(bytes(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1))),
            "loopback");
        assertTrue(
            HostPolicy
                .privateAddress(InetAddress.getByAddress(bytes(0xFE, 0x80, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1))),
            "link local");
        assertTrue(
            HostPolicy
                .privateAddress(InetAddress.getByAddress(bytes(0xFC, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1))),
            "ula fc00::");
        assertTrue(
            HostPolicy
                .privateAddress(InetAddress.getByAddress(bytes(0xFD, 0x12, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1))),
            "ula fd00::");
        assertFalse(
            HostPolicy.privateAddress(
                InetAddress.getByAddress(bytes(0x20, 0x01, 0x0D, 0xB8, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1))),
            "global");
    }

    @Test
    @DisplayName("nat64 и 6to4 прячут ipv4 внутри ipv6 и закрыты целиком")
    void translatedIpv4IsBlocked() throws IOException {
        assertTrue(
            HostPolicy.privateAddress(
                InetAddress.getByAddress(bytes(0x00, 0x64, 0xFF, 0x9B, 0, 0, 0, 0, 0, 0, 0, 0, 8, 8, 8, 8))),
            "nat64 64:ff9b::/96 с публичным ipv4 внутри");
        assertFalse(
            HostPolicy.privateAddress(
                InetAddress.getByAddress(bytes(0x00, 0x64, 0xFF, 0x9C, 0, 0, 0, 0, 0, 0, 0, 0, 8, 8, 8, 8))),
            "соседний префикс не nat64");
        assertFalse(
            HostPolicy
                .privateAddress(InetAddress.getByAddress(bytes(0x64, 0x64, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1))),
            "обычный адрес с первым байтом 0x64");
        assertTrue(
            HostPolicy.privateAddress(
                InetAddress.getByAddress(bytes(0x20, 0x02, 0x0A, 0x00, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1))),
            "6to4 2002::/16");
    }

    @Test
    @DisplayName("пустой список допускает любые хосты, точка впереди допускает поддомены")
    void allowListMatchesHosts() {
        assertTrue(HostPolicy.hostAllowed("any.host", null), "без списка");
        assertTrue(HostPolicy.hostAllowed("any.host", Collections.<String>emptyList()), "пустой список");

        List<String> exact = Arrays.asList("example.com");
        assertTrue(HostPolicy.hostAllowed("example.com", exact), "точное имя");
        assertFalse(HostPolicy.hostAllowed("img.example.com", exact), "поддомен мимо точного имени");

        List<String> wide = Arrays.asList(".example.com");
        assertTrue(HostPolicy.hostAllowed("example.com", wide), "сам домен");
        assertTrue(HostPolicy.hostAllowed("img.example.com", wide), "поддомен");
        assertTrue(HostPolicy.hostAllowed("deep.IMG.Example.COM", wide), "регистр не важен");
        assertFalse(HostPolicy.hostAllowed("notexample.com", wide), "чужой суффикс не проходит");

        List<String> sparse = Arrays.asList("", null, "other.net");
        assertTrue(HostPolicy.hostAllowed("other.net", sparse), "пустые записи пропускаются");
        assertFalse(HostPolicy.hostAllowed("example.com", sparse), "остальные закрыты");
    }

    @Test
    @DisplayName("хвостовая точка полного имени не мешает сравнению")
    void trailingDotIsIgnored() {
        List<String> wide = Arrays.asList(".example.com");
        assertTrue(HostPolicy.hostAllowed("example.com.", wide), "сам домен с точкой");
        assertTrue(HostPolicy.hostAllowed("img.example.com.", wide), "поддомен с точкой");
        assertFalse(HostPolicy.hostAllowed("other.net.", wide), "чужой с точкой всё равно чужой");

        List<String> dotted = Arrays.asList(".example.com.");
        assertTrue(HostPolicy.hostAllowed("img.example.com", dotted), "точка в записи списка");

        List<String> exact = Arrays.asList("example.com");
        assertTrue(HostPolicy.hostAllowed("Example.COM.", exact), "точный хост с точкой и регистром");
    }

    @Test
    @DisplayName("адрес с приватным адресом не проходит, пока флаг не снят")
    void privateAddressIsRefusedWhileBlocked() throws IOException {
        ImageLimits saved = ImageLimits.current();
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
            assertThrows(IOException.class, () -> HostPolicy.check("http://127.0.0.1/avatar.png"), "loopback");
            assertThrows(IOException.class, () -> HostPolicy.check("http://10.0.0.1/avatar.png"), "site local");
            assertThrows(IOException.class, () -> HostPolicy.check("http://[fd00::1]/avatar.png"), "ula");
            assertThrows(IOException.class, () -> HostPolicy.check("ftp://127.0.0.1/avatar.png"), "чужой протокол");
        } finally {
            ImageLimits.install(saved);
        }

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
        try {
            HostPolicy.check("http://127.0.0.1/avatar.png");
        } finally {
            ImageLimits.install(saved);
        }
    }

    @Test
    @DisplayName("непустой список оставляет только перечисленные хосты")
    void allowListLimitsChecks() throws IOException {
        ImageLimits saved = ImageLimits.current();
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
                Arrays.asList(".example.com")));
        try {
            HostPolicy.check("https://img.example.com/a.png");
            assertThrows(IOException.class, () -> HostPolicy.check("http://127.0.0.1/a.png"), "не из списка");
        } finally {
            ImageLimits.install(saved);
        }
    }

    private static byte[] bytes(int... groups) {
        byte[] address = new byte[groups.length];
        for (int i = 0; i < groups.length; i++) {
            address[i] = (byte) groups[i];
        }
        return address;
    }
}
