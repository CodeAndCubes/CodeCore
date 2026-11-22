package com.mrleonardos.codecore.neoforge;

import java.util.Optional;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import org.apache.logging.log4j.Logger;

import com.mrleonardos.codecore.CoreConstants;
import com.mrleonardos.codecore.api.actor.PlayerRef;
import com.mrleonardos.codecore.api.net.ArrayBuffer;
import com.mrleonardos.codecore.api.net.NetChannel;
import com.mrleonardos.codecore.api.net.Packet;
import com.mrleonardos.codecore.api.net.PacketSide;
import com.mrleonardos.codecore.internal.net.PacketTypes;

final class NeoChannel implements NetChannel {

    private static final int MAX_PAYLOAD_BYTES = 1024 * 1024;

    private final String name;
    private final PacketTypes types;
    private final Logger log;
    private final CustomPacketPayload.Type<Envelope> type;
    private final StreamCodec<FriendlyByteBuf, Envelope> codec;

    NeoChannel(String name, Logger log) {
        this.name = name;
        this.types = new PacketTypes(name);
        this.log = log;
        this.type = new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(CoreConstants.MODID, name));
        this.codec = StreamCodec.of(
            (buffer, envelope) -> {
                buffer.writeVarInt(envelope.id);
                buffer.writeByteArray(envelope.bytes);
            },
            buffer -> new Envelope(type, buffer.readVarInt(), buffer.readByteArray(MAX_PAYLOAD_BYTES)));
    }

    void register(PayloadRegistrar registrar) {
        registrar.playBidirectional(type, codec, this::receive);
    }

    @Override
    public <T extends Packet> void register(Class<T> packetType, PacketSide side) {
        types.register(packetType, side);
    }

    @Override
    public void toPlayer(Packet packet, PlayerRef player) {
        types.requireOutbound(packet, PacketSide.CLIENT_BOUND);
        ServerPlayer online = NeoPlayers.online(player);
        if (online != null) {
            PacketDistributor.sendToPlayer(online, envelope(packet));
        }
    }

    @Override
    public void toPlayers(Packet packet, Iterable<PlayerRef> players) {
        for (PlayerRef player : players) {
            toPlayer(packet, player);
        }
    }

    @Override
    public void toAll(Packet packet) {
        types.requireOutbound(packet, PacketSide.CLIENT_BOUND);
        PacketDistributor.sendToAllPlayers(envelope(packet));
    }

    @Override
    public void toServer(Packet packet) {
        types.requireOutbound(packet, PacketSide.SERVER_BOUND);
        PacketDistributor.sendToServer(envelope(packet));
    }

    private Envelope envelope(Packet packet) {
        ArrayBuffer buffer = new ArrayBuffer();
        packet.write(buffer);
        return new Envelope(type, types.id(packet.getClass()), buffer.toByteArray());
    }

    private void receive(Envelope envelope, IPayloadContext context) {
        Class<? extends Packet> packetType = types.type(envelope.id);
        if (packetType == null) {
            log.warn("Dropped packet {} unknown on channel {}", envelope.id, name);
            return;
        }
        boolean onServer = context.flow()
            .isServerbound();
        if ((types.side(packetType) == PacketSide.SERVER_BOUND) != onServer) {
            log.warn("Dropped {} received on the wrong side of channel {}", packetType.getName(), name);
            return;
        }
        Packet packet;
        try {
            packet = packetType.getDeclaredConstructor()
                .newInstance();
            packet.read(ArrayBuffer.wrap(envelope.bytes));
        } catch (ReflectiveOperationException | RuntimeException broken) {
            log.error("Packet handling failed on channel " + name, broken);
            return;
        }
        Optional<PlayerRef> sender = onServer ? Optional.of(NeoPlayers.ref(context.player())) : Optional.empty();
        context.enqueueWork(() -> packet.handle(new NeoPacketContext(sender, onServer)));
    }

    static final class Envelope implements CustomPacketPayload {

        private final Type<Envelope> type;
        private final int id;
        private final byte[] bytes;

        Envelope(Type<Envelope> type, int id, byte[] bytes) {
            this.type = type;
            this.id = id;
            this.bytes = bytes;
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return type;
        }
    }
}
