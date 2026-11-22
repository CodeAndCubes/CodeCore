package com.mrleonardos.codecore.neoforge;

import java.util.Optional;

import com.mrleonardos.codecore.api.actor.PlayerRef;
import com.mrleonardos.codecore.api.net.PacketContext;

final class NeoPacketContext implements PacketContext {

    private final Optional<PlayerRef> player;
    private final boolean onServer;

    NeoPacketContext(Optional<PlayerRef> player, boolean onServer) {
        this.player = player;
        this.onServer = onServer;
    }

    @Override
    public Optional<PlayerRef> player() {
        return player;
    }

    @Override
    public boolean onServer() {
        return onServer;
    }
}
