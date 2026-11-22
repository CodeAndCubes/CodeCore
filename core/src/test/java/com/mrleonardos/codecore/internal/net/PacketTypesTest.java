package com.mrleonardos.codecore.internal.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.mrleonardos.codecore.api.asset.AssetFailure;
import com.mrleonardos.codecore.api.net.PacketSide;

class PacketTypesTest {

    @Test
    @DisplayName("номер типа задаёт порядок регистрации")
    void idFollowsTheRegistrationOrder() {
        PacketTypes types = new PacketTypes("codecore");

        assertEquals(0, types.register(AssetManifestPacket.class, PacketSide.CLIENT_BOUND));
        assertEquals(1, types.register(AssetRequestPacket.class, PacketSide.SERVER_BOUND));

        assertSame(AssetRequestPacket.class, types.type(1));
        assertEquals(0, types.id(AssetManifestPacket.class));
        assertNull(types.type(2));
        assertNull(types.type(-1));
    }

    @Test
    @DisplayName("повторная регистрация отклоняется")
    void duplicateIsRefused() {
        PacketTypes types = new PacketTypes("codecore");
        types.register(AssetManifestPacket.class, PacketSide.CLIENT_BOUND);

        assertThrows(
            IllegalStateException.class,
            () -> types.register(AssetManifestPacket.class, PacketSide.CLIENT_BOUND));
    }

    @Test
    @DisplayName("отправка чужого или не в ту сторону пакета отклоняется")
    void outboundIsChecked() {
        PacketTypes types = new PacketTypes("codecore");
        types.register(AssetRefusedPacket.class, PacketSide.CLIENT_BOUND);

        types.requireOutbound(new AssetRefusedPacket("a", AssetFailure.UNKNOWN), PacketSide.CLIENT_BOUND);
        assertThrows(
            IllegalStateException.class,
            () -> types.requireOutbound(new AssetRefusedPacket("a", AssetFailure.UNKNOWN), PacketSide.SERVER_BOUND));
        assertThrows(
            IllegalStateException.class,
            () -> types.requireOutbound(new AssetRequestPacket("a"), PacketSide.SERVER_BOUND));
    }
}
