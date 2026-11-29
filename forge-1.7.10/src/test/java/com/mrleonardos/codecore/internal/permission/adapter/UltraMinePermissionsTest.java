package com.mrleonardos.codecore.internal.permission.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.ultramine.core.service.ServiceBytecodeAdapter;
import org.ultramine.server.PermissionHandler;

import com.mrleonardos.codecore.api.command.FakeSender;
import com.mrleonardos.codecore.api.service.PermissionService;

class UltraMinePermissionsTest {

    @Test
    @DisplayName("адаптер поднимается, когда ядро UltraMine есть")
    void adapterAppears() {
        assertNotNull(UltraMinePermissions.create());
    }

    @Test
    @DisplayName("новое ядро: права и мета берутся из сервиса Permissions, который подменяет мод прав")
    void serviceOfNewCore() {
        ServiceBytecodeAdapter.allow("Steve", "codecosmetics.slot.back");
        ServiceBytecodeAdapter.meta("Steve", "prefix", "[VIP]");
        UltraMinePermissions service = UltraMinePermissions.fromService();

        assertNotNull(service);
        assertTrue(service.has(FakeSender.player(UUID.randomUUID(), "Steve"), "codecosmetics.slot.back"));
        assertFalse(service.has(FakeSender.player(UUID.randomUUID(), "Steve"), "codecosmetics.slot.hat"));
        assertEquals("[VIP]", service.metaByName("Steve", "prefix", "нет"));
        assertEquals("нет", service.metaByName("Steve", "suffix", "нет"));
    }

    @Test
    @DisplayName("старое ядро: права берутся из PermissionHandler по нику")
    void handlerOfOldCore() {
        PermissionHandler.allow("Alex", "codechat.admin");
        UltraMinePermissions handler = UltraMinePermissions.fromHandler();

        assertNotNull(handler);
        assertTrue(handler.has(FakeSender.player(UUID.randomUUID(), "Alex"), "codechat.admin"));
        assertFalse(handler.has(FakeSender.player(UUID.randomUUID(), "Alex"), "codechat.mute"));
    }

    @Test
    @DisplayName("консоль проходит любую проверку")
    void consoleIsAllowed() {
        assertTrue(
            UltraMinePermissions.create()
                .has(FakeSender.console(), "codecosmetics.command.give"));
    }

    @Test
    @DisplayName("без сервера ник не находится и права не выдаются")
    void withoutServerNothingIsGranted() {
        PermissionService service = UltraMinePermissions.create();
        UUID player = UUID.randomUUID();

        assertFalse(service.has(player, "codechat.admin"));
        assertEquals("нет", service.meta(player, "prefix", "нет"));
    }
}
