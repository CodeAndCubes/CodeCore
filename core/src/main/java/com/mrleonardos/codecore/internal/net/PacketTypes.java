package com.mrleonardos.codecore.internal.net;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import com.mrleonardos.codecore.api.net.Packet;
import com.mrleonardos.codecore.api.net.PacketSide;

public final class PacketTypes {

    public static final int MAX_PACKET_TYPES = 256;

    private final String channel;
    private final List<Class<? extends Packet>> byId = new CopyOnWriteArrayList<>();
    private final Map<Class<? extends Packet>, PacketSide> sides = new ConcurrentHashMap<>();

    public PacketTypes(String channel) {
        this.channel = channel;
    }

    public synchronized int register(Class<? extends Packet> type, PacketSide side) {
        if (sides.containsKey(type)) {
            throw new IllegalStateException(
                "Packet " + type.getName() + " is already registered on channel " + channel);
        }
        if (byId.size() >= MAX_PACKET_TYPES) {
            throw new IllegalStateException(
                "Channel " + channel + " cannot hold more than " + MAX_PACKET_TYPES + " packet types");
        }
        byId.add(type);
        sides.put(type, side);
        return byId.size() - 1;
    }

    public Map<Class<? extends Packet>, PacketSide> sides() {
        return Collections.unmodifiableMap(sides);
    }

    public PacketSide side(Class<?> type) {
        return sides.get(type);
    }

    public int id(Class<?> type) {
        return byId.indexOf(type);
    }

    public Class<? extends Packet> type(int id) {
        return id < 0 || id >= byId.size() ? null : byId.get(id);
    }

    public void requireOutbound(Packet packet, PacketSide direction) {
        PacketSide declared = sides.get(packet.getClass());
        if (declared == null) {
            throw new IllegalStateException(
                "Packet " + packet.getClass()
                    .getName() + " is not registered on channel " + channel);
        }
        if (declared != direction) {
            throw new IllegalStateException(
                "Packet " + packet.getClass()
                    .getName() + " is " + declared + " and cannot be sent as " + direction);
        }
    }
}
