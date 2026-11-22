package com.mrleonardos.codecore.neoforge;

import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

import com.mrleonardos.codecore.internal.CoreRuntimeImpl;

final class NeoClient {

    private NeoClient() {}

    static void install(CoreRuntimeImpl runtime) {
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> runtime.tickDriver()
            .clientTickEnded());
    }
}
