package com.mrleonardos.codecore.neoforge;

import java.util.UUID;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import com.mrleonardos.codecore.api.actor.PlayerDirectory;
import com.mrleonardos.codecore.internal.CorePlatform;
import com.mrleonardos.codecore.internal.net.ChannelFactory;

final class NeoPlatform implements CorePlatform {

    private final NeoPlayers players = new NeoPlayers();
    private final NeoCommands commands = new NeoCommands();
    private final NeoNetwork network;

    NeoPlatform(NeoNetwork network) {
        this.network = network;
    }

    @Override
    public PlayerDirectory players() {
        return players;
    }

    @Override
    public NeoCommands commands() {
        return commands;
    }

    @Override
    public ChannelFactory channels() {
        return network.factory();
    }

    @Override
    public boolean isOperator(UUID playerId) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return false;
        }
        ServerPlayer player = server.getPlayerList()
            .getPlayer(playerId);
        return player != null && server.getPlayerList()
            .isOp(player.getGameProfile());
    }

    @Override
    public boolean serverBound() {
        if (FMLEnvironment.dist.isDedicatedServer()) {
            return true;
        }
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        return server != null && server.isSameThread();
    }
}
