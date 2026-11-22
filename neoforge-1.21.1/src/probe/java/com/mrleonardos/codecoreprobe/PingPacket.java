package com.mrleonardos.codecoreprobe;

import com.mrleonardos.codecore.api.net.Codec;
import com.mrleonardos.codecore.api.net.CodeBuffer;
import com.mrleonardos.codecore.api.net.Packet;
import com.mrleonardos.codecore.api.net.PacketContext;

public final class PingPacket extends Packet {

    private String text;

    public PingPacket() {}

    PingPacket(String text) {
        this.text = text;
    }

    @Override
    public void write(CodeBuffer buffer) {
        Codec.writeString(buffer, text);
    }

    @Override
    public void read(CodeBuffer buffer) {
        text = Codec.readString(buffer);
    }

    @Override
    public void handle(PacketContext context) {
        ProbeMod.LOG.info(
            "Probe ping '{}' from {} handled on thread {}",
            text,
            context.player()
                .map(player -> player.name())
                .orElse("?"),
            Thread.currentThread()
                .getName());
        context.player()
            .ifPresent(player -> ProbeMod.channel()
                .toPlayer(new PongPacket("pong for " + text), player));
    }
}
