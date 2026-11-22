package com.mrleonardos.codecore.internal;

import java.util.UUID;

import org.apache.logging.log4j.Logger;

import com.mrleonardos.codecore.api.actor.PlayerDirectory;
import com.mrleonardos.codecore.internal.command.CommandServiceImpl;
import com.mrleonardos.codecore.internal.net.ChannelFactory;
import com.mrleonardos.codecore.internal.net.NetChannelImpl;
import com.mrleonardos.codecore.internal.permission.OperatorLookup;
import com.mrleonardos.codecore.internal.schedule.RunningSide;
import com.mrleonardos.codecore.platform.ServerPlayers;

public final class ForgePlatform implements CorePlatform {

    private final ServerPlayers players = new ServerPlayers();
    private final CommandServiceImpl commands;

    public ForgePlatform(Logger log) {
        this.commands = new CommandServiceImpl(log);
    }

    @Override
    public PlayerDirectory players() {
        return players;
    }

    @Override
    public CommandServiceImpl commands() {
        return commands;
    }

    @Override
    public ChannelFactory channels() {
        return NetChannelImpl::new;
    }

    @Override
    public boolean isOperator(UUID playerId) {
        return OperatorLookup.isOperator(playerId);
    }

    @Override
    public boolean serverBound() {
        return RunningSide.serverBound();
    }
}
