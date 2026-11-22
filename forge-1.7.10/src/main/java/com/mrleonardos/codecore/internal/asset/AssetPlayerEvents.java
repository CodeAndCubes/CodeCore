package com.mrleonardos.codecore.internal.asset;

import com.mrleonardos.codecore.platform.PlayerRefs;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;

public final class AssetPlayerEvents {

    private final AssetServer server;

    public AssetPlayerEvents(AssetServer server) {
        this.server = server;
    }

    @SubscribeEvent
    public void onPlayerJoined(PlayerEvent.PlayerLoggedInEvent event) {
        server.joined(PlayerRefs.of(event.player));
    }

    @SubscribeEvent
    public void onPlayerLeft(PlayerEvent.PlayerLoggedOutEvent event) {
        server.left(event.player.getUniqueID());
    }
}
