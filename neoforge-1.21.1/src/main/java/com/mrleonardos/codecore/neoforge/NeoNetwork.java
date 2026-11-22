package com.mrleonardos.codecore.neoforge;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import org.apache.logging.log4j.Logger;

import com.mrleonardos.codecore.CoreConstants;
import com.mrleonardos.codecore.api.net.NetChannel;
import com.mrleonardos.codecore.internal.net.ChannelFactory;

final class NeoNetwork {

    private static final String PROTOCOL = "1";

    private final List<NeoChannel> channels = new CopyOnWriteArrayList<>();

    ChannelFactory factory() {
        return (name, scheduler, log) -> open(name, log);
    }

    private NetChannel open(String name, Logger log) {
        NeoChannel channel = new NeoChannel(name, log);
        channels.add(channel);
        return channel;
    }

    void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(CoreConstants.MODID)
            .versioned(PROTOCOL);
        for (NeoChannel channel : channels) {
            channel.register(registrar);
        }
    }
}
