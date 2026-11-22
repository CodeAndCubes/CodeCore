package com.mrleonardos.codecore.internal.schedule;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

public final class ForgeTicks {

    private final TickDriver driver;

    public ForgeTicks(TickDriver driver) {
        this.driver = driver;
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            driver.serverTickEnded();
        }
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            driver.clientTickEnded();
        }
    }
}
