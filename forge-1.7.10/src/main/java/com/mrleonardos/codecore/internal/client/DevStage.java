package com.mrleonardos.codecore.internal.client;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;

import org.apache.logging.log4j.Logger;

import cpw.mods.fml.client.FMLClientHandler;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

public final class DevStage {

    private static final String PROPERTY = "codecore.devStage";

    private final Deque<String> steps;
    private final Logger log;
    private boolean launched;
    private int waitTicks;
    private String pendingShot;

    private DevStage(Deque<String> steps, Logger log) {
        this.steps = steps;
        this.log = log;
    }

    public static void installIfRequested(Logger log) {
        String file = System.getProperty(PROPERTY);
        if (file == null || file.isEmpty()) {
            return;
        }
        try {
            List<String> lines = Files.readAllLines(Paths.get(file), StandardCharsets.UTF_8);
            Deque<String> steps = new ArrayDeque<>();
            for (String line : lines) {
                String trimmed = line.trim();
                if (!trimmed.isEmpty() && !trimmed.startsWith("#")) {
                    steps.add(trimmed);
                }
            }
            FMLCommonHandler.instance()
                .bus()
                .register(new DevStage(steps, log));
            log.info("Dev stage runs {} step(s) from {}", steps.size(), file);
        } catch (IOException unreadable) {
            log.error("Dev stage file {} is unreadable", file, unreadable);
        }
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft minecraft = Minecraft.getMinecraft();
        minecraft.gameSettings.pauseOnLostFocus = false;
        minecraft.gameSettings.clouds = false;
        if (!launched) {
            if (minecraft.currentScreen instanceof GuiMainMenu && !steps.isEmpty()
                && steps.peek()
                    .startsWith("world ")) {
                String name = steps.poll()
                    .substring(6);
                launched = true;
                minecraft.launchIntegratedServer(
                    name,
                    name,
                    new WorldSettings(0L, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT)
                        .enableCommands());
            } else if (minecraft.currentScreen instanceof GuiMainMenu && !steps.isEmpty()
                && steps.peek()
                    .startsWith("join ")) {
                        String address = steps.poll()
                            .substring(5)
                            .trim();
                        launched = true;
                        FMLClientHandler.instance()
                            .setupServerList();
                        FMLClientHandler.instance()
                            .connectToServer(minecraft.currentScreen, new ServerData(address, address));
                    }
            return;
        }
        if (minecraft.theWorld == null || minecraft.thePlayer == null || pendingShot != null) {
            return;
        }
        if (minecraft.currentScreen instanceof GuiIngameMenu) {
            minecraft.displayGuiScreen(null);
        }
        if (waitTicks > 0) {
            waitTicks--;
            return;
        }
        String step = steps.poll();
        if (step == null) {
            return;
        }
        log.info("Dev stage step: {}", step);
        if (step.startsWith("wait ")) {
            waitTicks = Integer.parseInt(step.substring(5));
        } else if (step.startsWith("chat ")) {
            minecraft.thePlayer.sendChatMessage(step.substring(5));
        } else if (step.equals("screen chat")) {
            minecraft.displayGuiScreen(new GuiChat());
        } else if (step.equals("screen close")) {
            minecraft.displayGuiScreen(null);
        } else if (step.startsWith("shot ")) {
            pendingShot = step.substring(5);
        } else if (step.startsWith("look ")) {
            String[] angles = step.substring(5)
                .trim()
                .split(" +");
            minecraft.thePlayer.rotationYaw = Float.parseFloat(angles[0]);
            minecraft.thePlayer.rotationPitch = Float.parseFloat(angles[1]);
            minecraft.thePlayer.prevRotationYaw = minecraft.thePlayer.rotationYaw;
            minecraft.thePlayer.prevRotationPitch = minecraft.thePlayer.rotationPitch;
        } else if (step.startsWith("view ")) {
            minecraft.gameSettings.thirdPersonView = Integer.parseInt(
                step.substring(5)
                    .trim());
        } else if (step.startsWith("fly ")) {
            minecraft.thePlayer.capabilities.isFlying = "on".equals(
                step.substring(4)
                    .trim());
            minecraft.thePlayer.sendPlayerAbilities();
        } else if (step.startsWith("click ")) {
            click(minecraft, step.substring(6));
        } else if (step.startsWith("walk ")) {
            hold(minecraft.gameSettings.keyBindForward, step.substring(5));
        } else if (step.startsWith("sprint ")) {
            hold(minecraft.gameSettings.keyBindSprint, step.substring(7));
        } else if (step.equals("use")) {
            use(minecraft);
        } else if (step.equals("quit")) {
            minecraft.shutdown();
        } else {
            log.warn("Dev stage does not know step {}", step);
        }
    }

    private void click(Minecraft minecraft, String at) {
        GuiScreen screen = minecraft.currentScreen;
        if (screen == null) {
            log.warn("Dev stage click: no screen is open");
            return;
        }
        String[] parts = at.trim()
            .split(" +");
        int x = Integer.parseInt(parts[0]);
        int y = Integer.parseInt(parts[1]);
        try {
            Method press = GuiScreen.class.getDeclaredMethod("mouseClicked", int.class, int.class, int.class);
            Method release = GuiScreen.class.getDeclaredMethod("mouseMovedOrUp", int.class, int.class, int.class);
            press.setAccessible(true);
            release.setAccessible(true);
            press.invoke(screen, x, y, 0);
            release.invoke(screen, x, y, 0);
        } catch (ReflectiveOperationException failure) {
            log.warn("Dev stage click failed: {}", failure.toString());
        }
    }

    private static void hold(KeyBinding key, String state) {
        KeyBinding.setKeyBindState(key.getKeyCode(), "on".equals(state.trim()));
    }

    private void use(Minecraft minecraft) {
        MovingObjectPosition target = minecraft.objectMouseOver;
        ItemStack held = minecraft.thePlayer.getHeldItem();
        if (held == null) {
            log.warn("Dev stage use: nothing in hand");
            return;
        }
        if (target == null || target.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) {
            minecraft.playerController.sendUseItem(minecraft.thePlayer, minecraft.theWorld, held);
            return;
        }
        minecraft.playerController.onPlayerRightClick(
            minecraft.thePlayer,
            minecraft.theWorld,
            held,
            target.blockX,
            target.blockY,
            target.blockZ,
            target.sideHit,
            target.hitVec);
    }

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END || pendingShot == null) {
            return;
        }
        Minecraft minecraft = Minecraft.getMinecraft();
        ScreenShotHelper.saveScreenshot(
            minecraft.mcDataDir,
            pendingShot + ".png",
            minecraft.displayWidth,
            minecraft.displayHeight,
            minecraft.getFramebuffer());
        log.info("Dev stage shot {}", pendingShot);
        pendingShot = null;
    }
}
