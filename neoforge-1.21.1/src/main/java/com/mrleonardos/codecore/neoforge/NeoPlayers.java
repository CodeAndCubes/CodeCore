package com.mrleonardos.codecore.neoforge;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import com.mrleonardos.codecore.api.actor.PlayerDirectory;
import com.mrleonardos.codecore.api.actor.PlayerRef;

public final class NeoPlayers implements PlayerDirectory {

    public static PlayerRef ref(Player player) {
        return PlayerRef.of(
            player.getUUID(),
            player.getGameProfile()
                .getName());
    }

    public static ServerPlayer online(PlayerRef player) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        return server == null ? null
            : server.getPlayerList()
                .getPlayer(player.id());
    }

    @Override
    public Optional<PlayerRef> byName(String name) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(
            server.getPlayerList()
                .getPlayerByName(name))
            .map(NeoPlayers::ref);
    }

    @Override
    public Optional<PlayerRef> byId(UUID id) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(
            server.getPlayerList()
                .getPlayer(id))
            .map(NeoPlayers::ref);
    }

    @Override
    public List<PlayerRef> online() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return Collections.emptyList();
        }
        List<PlayerRef> players = new ArrayList<>();
        for (ServerPlayer player : server.getPlayerList()
            .getPlayers()) {
            players.add(ref(player));
        }
        return players;
    }

    @Override
    public List<String> onlineNames() {
        List<String> names = new ArrayList<>();
        for (PlayerRef player : online()) {
            names.add(player.name());
        }
        return names;
    }
}
