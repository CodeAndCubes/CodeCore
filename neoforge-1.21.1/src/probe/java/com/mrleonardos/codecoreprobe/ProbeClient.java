package com.mrleonardos.codecoreprobe;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

final class ProbeClient {

    private static final String JOIN = "codecoreprobe.join";
    private static final int PING_AFTER_TICKS = 40;
    private static final int SHOT_AFTER_TICKS = 20;
    private static final int STOP_AFTER_TICKS = 10;

    private static boolean joining;
    private static int inWorldTicks;
    private static boolean pinged;
    private static String pong;
    private static int screenTicks = -1;

    private ProbeClient() {}

    static void install() {
        NeoForge.EVENT_BUS.addListener(ProbeClient::onTick);
    }

    static void pongReceived(String text) {
        pong = text;
    }

    private static void join(Minecraft minecraft, String target) {
        joining = true;
        minecraft.options.pauseOnLostFocus = false;
        minecraft.options.onboardAccessibility = false;
        ProbeMod.LOG.info("Probe joins {}", target);
        ConnectScreen.startConnecting(
            new TitleScreen(),
            minecraft,
            ServerAddress.parseString(target),
            new ServerData("probe", target, ServerData.Type.OTHER),
            false,
            null);
    }

    private static void onTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        String target = System.getProperty(JOIN);
        if (target == null) {
            return;
        }
        if (!joining && minecraft.getOverlay() == null && minecraft.screen != null && minecraft.level == null) {
            join(minecraft, target);
            return;
        }
        if (minecraft.player == null) {
            return;
        }
        inWorldTicks++;
        if (!pinged && inWorldTicks >= PING_AFTER_TICKS) {
            pinged = true;
            ProbeMod.channel()
                .toServer(new PingPacket("hello from " + minecraft.player.getGameProfile()
                    .getName()));
        }
        if (pong != null && screenTicks < 0) {
            screenTicks = 0;
            minecraft.setScreen(new ProbeScreen(pong));
        }
        if (screenTicks < 0) {
            return;
        }
        screenTicks++;
        if (screenTicks == SHOT_AFTER_TICKS) {
            Screenshot.grab(
                minecraft.gameDirectory,
                "probe_painter.png",
                minecraft.getMainRenderTarget(),
                message -> ProbeMod.LOG.info("Probe shot: {}", message.getString()));
        }
        if (screenTicks == SHOT_AFTER_TICKS + STOP_AFTER_TICKS) {
            ProbeMod.LOG.info("Probe leaves the server and stops the client");
            minecraft.stop();
        }
    }
}
