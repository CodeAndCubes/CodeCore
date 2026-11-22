package com.mrleonardos.codecoreprobe;

import java.util.Optional;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.mrleonardos.codecore.api.CodeApi;
import com.mrleonardos.codecore.api.adapter.RoleSpec;
import com.mrleonardos.codecore.api.net.NetChannel;
import com.mrleonardos.codecore.api.net.PacketSide;
import com.mrleonardos.codecore.api.service.PermissionService;

@Mod(ProbeMod.MODID)
public final class ProbeMod {

    public static final String MODID = "codecoreprobe";
    public static final Logger LOG = LogManager.getLogger("CodeCoreProbe");

    private static NetChannel channel;

    public ProbeMod(IEventBus modBus) {
        CodeApi.adapters()
            .declareRole(
                RoleSpec.of(ProbeAdapter.ROLE)
                    .services(ProbeGreeting.class)
                    .build());
        channel = CodeApi.network()
            .open(MODID);
        channel.register(PingPacket.class, PacketSide.SERVER_BOUND);
        channel.register(PongPacket.class, PacketSide.CLIENT_BOUND);
        modBus.addListener(this::onCommonSetup);
        NeoForge.EVENT_BUS.addListener(this::onServerStarting);
        NeoForge.EVENT_BUS.addListener(this::onPlayerJoined);
        NeoForge.EVENT_BUS.addListener(this::onPlayerLeft);
        if (FMLEnvironment.dist.isClient()) {
            ProbeClient.install();
        }
    }

    static NetChannel channel() {
        return channel;
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        CodeApi.adapters()
            .offer(new ProbeAdapter());
        LOG.info(
            "Probe offered role {} on thread {}",
            ProbeAdapter.ROLE,
            Thread.currentThread()
                .getName());
    }

    private void onServerStarting(ServerStartingEvent event) {
        LOG.info(
            "Probe sees role {} held by {}, service says '{}'",
            ProbeAdapter.ROLE,
            CodeApi.adapters()
                .owner(ProbeAdapter.ROLE),
            CodeApi.services()
                .require(ProbeGreeting.class)
                .hello());
    }

    private void onPlayerJoined(PlayerEvent.PlayerLoggedInEvent event) {
        PermissionService permissions = CodeApi.services()
            .require(PermissionService.class);
        LOG.info(
            "Probe asks permissions for {}: codecoreprobe.test={}, group={}",
            event.getEntity()
                .getGameProfile()
                .getName(),
            permissions.has(
                event.getEntity()
                    .getUUID(),
                "codecoreprobe.test"),
            Optional.ofNullable(
                permissions.group(
                    event.getEntity()
                        .getUUID()))
                .orElse("-"));
    }

    private void onPlayerLeft(PlayerEvent.PlayerLoggedOutEvent event) {
        if (Boolean.getBoolean("codecoreprobe.halt") && event.getEntity()
            .getServer() != null) {
            LOG.info("Probe stops the server after the player left");
            event.getEntity()
                .getServer()
                .halt(false);
        }
    }
}
