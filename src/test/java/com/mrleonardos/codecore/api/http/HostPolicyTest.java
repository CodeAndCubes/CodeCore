package com.mrleonardos.codecore.api.http;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.InetAddress;
import java.util.Arrays;
import java.util.Collections;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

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
        assertTrue(
            HostPolicy.of(false, null)
                .hostAllowed("any.host"),
            "без списка");
        assertTrue(
            HostPolicy.of(false, Collections.<String>emptyList())
                .hostAllowed("any.host"),
            "пустой список");

        HostPolicy exact = HostPolicy.of(false, Arrays.asList("example.com"));
        assertTrue(exact.hostAllowed("example.com"), "точное имя");
        assertFalse(exact.hostAllowed("img.example.com"), "поддомен мимо точного имени");

        HostPolicy wide = HostPolicy.of(false, Arrays.asList(".example.com"));
        assertTrue(wide.hostAllowed("example.com"), "сам домен");
        assertTrue(wide.hostAllowed("img.example.com"), "поддомен");
        assertTrue(wide.hostAllowed("deep.IMG.Example.COM"), "регистр не важен");
        assertFalse(wide.hostAllowed("notexample.com"), "чужой суффикс не проходит");

        HostPolicy sparse = HostPolicy.of(false, Arrays.asList("", null, "other.net"));
        assertTrue(sparse.hostAllowed("other.net"), "пустые записи пропускаются");
        assertFalse(sparse.hostAllowed("example.com"), "остальные закрыты");
    }

    @Test
    @DisplayName("хвостовая точка полного имени не мешает сравнению")
    void trailingDotIsIgnored() {
        HostPolicy wide = HostPolicy.of(false, Arrays.asList(".example.com"));
        assertTrue(wide.hostAllowed("example.com."), "сам домен с точкой");
        assertTrue(wide.hostAllowed("img.example.com."), "поддомен с точкой");
        assertFalse(wide.hostAllowed("other.net."), "чужой с точкой всё равно чужой");

        HostPolicy dotted = HostPolicy.of(false, Arrays.asList(".example.com."));
        assertTrue(dotted.hostAllowed("img.example.com"), "точка в записи списка");

        HostPolicy exact = HostPolicy.of(false, Arrays.asList("example.com"));
        assertTrue(exact.hostAllowed("Example.COM."), "точный хост с точкой и регистром");
    }

    @Test
    @DisplayName("адрес с приватным адресом не проходит, пока флаг не снят")
    void privateAddressIsRefusedWhileBlocked() throws IOException {
        HostPolicy strict = HostPolicy.of(true, Collections.<String>emptyList());
        assertThrows(IOException.class, () -> strict.check("http://127.0.0.1/avatar.png"), "loopback");
        assertThrows(IOException.class, () -> strict.check("http://10.0.0.1/avatar.png"), "site local");
        assertThrows(IOException.class, () -> strict.check("http://[fd00::1]/avatar.png"), "ula");
        assertThrows(IOException.class, () -> strict.check("ftp://127.0.0.1/avatar.png"), "чужой протокол");

        HostPolicy lax = HostPolicy.of(false, Collections.<String>emptyList());
        lax.check("http://127.0.0.1/avatar.png");
    }

    @Test
    @DisplayName("непустой список оставляет только перечисленные хосты")
    void allowListLimitsChecks() throws IOException {
        HostPolicy narrowed = HostPolicy.of(false, Arrays.asList(".example.com"));
        narrowed.check("https://img.example.com/a.png");
        assertThrows(IOException.class, () -> narrowed.check("http://127.0.0.1/a.png"), "не из списка");
    }

    private static byte[] bytes(int... groups) {
        byte[] address = new byte[groups.length];
        for (int i = 0; i < groups.length; i++) {
            address[i] = (byte) groups[i];
        }
        return address;
    }
}
