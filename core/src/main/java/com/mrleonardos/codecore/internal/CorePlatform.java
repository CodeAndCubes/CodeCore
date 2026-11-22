package com.mrleonardos.codecore.internal;

import java.util.UUID;

import com.mrleonardos.codecore.api.actor.PlayerDirectory;
import com.mrleonardos.codecore.api.command.CommandService;
import com.mrleonardos.codecore.internal.net.ChannelFactory;

public interface CorePlatform {

    PlayerDirectory players();

    CommandService commands();

    ChannelFactory channels();

    boolean isOperator(UUID playerId);

    boolean serverBound();
}
