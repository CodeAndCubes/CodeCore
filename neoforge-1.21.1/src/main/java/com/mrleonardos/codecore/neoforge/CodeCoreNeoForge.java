package com.mrleonardos.codecore.neoforge;

import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.event.lifecycle.InterModProcessEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.mrleonardos.codecore.CoreConstants;
import com.mrleonardos.codecore.api.CodeApi;
import com.mrleonardos.codecore.api.CorePhase;
import com.mrleonardos.codecore.internal.BuiltinRoles;
import com.mrleonardos.codecore.internal.BuiltinServices;
import com.mrleonardos.codecore.internal.CoreRuntimeImpl;
import com.mrleonardos.codecore.internal.net.CorePackets;

@Mod(CoreConstants.MODID)
public final class CodeCoreNeoForge {

    public static final Logger LOG = LogManager.getLogger(CoreConstants.MOD_NAME);

    private final NeoNetwork network = new NeoNetwork();
    private final NeoPlatform platform = new NeoPlatform(network);
    private final CoreRuntimeImpl runtime;

    public CodeCoreNeoForge(IEventBus modBus, ModContainer container) {
        runtime = new CoreRuntimeImpl(FMLPaths.CONFIGDIR.get(), platform, LOG);
        CodeApi.install(runtime);
        CorePackets.register();
        modBus.addListener(this::onCommonSetup);
        modBus.addListener(this::onInterModProcess);
        modBus.addListener(network::register);
        NeoForge.EVENT_BUS.addListener(this::onServerStarting);
        NeoForge.EVENT_BUS.addListener(this::onServerStopping);
        NeoForge.EVENT_BUS.addListener(this::onServerStopped);
        NeoForge.EVENT_BUS.addListener(this::onServerTick);
        NeoForge.EVENT_BUS.addListener(this::onPlayerJoined);
        NeoForge.EVENT_BUS.addListener(this::onPlayerLeft);
        if (FMLEnvironment.dist.isClient()) {
            NeoClient.install(runtime);
        }
        LOG.info("CodeCore {} is starting up on NeoForge", container.getModInfo()
            .getVersion());
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            runtime.enter(CorePhase.OFFER);
            BuiltinRoles.install(runtime.adapters(), runtime.sections(), platform::isOperator);
            BuiltinServices.install(runtime);
        });
    }

    private void onInterModProcess(InterModProcessEvent event) {
        event.enqueueWork(runtime::freeze);
    }

    private void onServerStarting(ServerStartingEvent event) {
        runtime.enter(CorePhase.SERVER_START);
        runtime.checkDatabases();
        runtime.attachWorld(
            event.getServer()
                .getWorldPath(LevelResource.ROOT));
        int waiting = platform.commands()
            .waiting();
        if (waiting > 0) {
            LOG.warn("{} command root(s) wait for the NeoForge command bridge, which is not ported yet", waiting);
        }
    }

    private void onServerStopping(ServerStoppingEvent event) {
        runtime.tickDriver()
            .stopped();
    }

    private void onServerStopped(ServerStoppedEvent event) {
        runtime.detachWorld();
        runtime.closeDatabases();
    }

    private void onServerTick(ServerTickEvent.Post event) {
        runtime.tickDriver()
            .serverTickEnded();
    }

    private void onPlayerJoined(PlayerEvent.PlayerLoggedInEvent event) {
        runtime.assetServer()
            .joined(NeoPlayers.ref(event.getEntity()));
    }

    private void onPlayerLeft(PlayerEvent.PlayerLoggedOutEvent event) {
        runtime.assetServer()
            .left(
                event.getEntity()
                    .getUUID());
    }
}
