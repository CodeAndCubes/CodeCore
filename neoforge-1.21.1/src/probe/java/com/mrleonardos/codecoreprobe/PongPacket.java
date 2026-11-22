package com.mrleonardos.codecoreprobe;

import com.mrleonardos.codecore.api.net.Codec;
import com.mrleonardos.codecore.api.net.CodeBuffer;
import com.mrleonardos.codecore.api.net.Packet;
import com.mrleonardos.codecore.api.net.PacketContext;

public final class PongPacket extends Packet {

    private String text;

    public PongPacket() {}

    PongPacket(String text) {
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
            "Probe pong '{}' handled on thread {}",
            text,
            Thread.currentThread()
                .getName());
        ProbeClient.pongReceived(text);
    }
}
