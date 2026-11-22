package com.mrleonardos.codecore.internal.net;

import com.mrleonardos.codecore.api.asset.Sha256;
import com.mrleonardos.codecore.api.net.Codec;
import com.mrleonardos.codecore.api.net.CodeBuffer;
import com.mrleonardos.codecore.api.net.MalformedPacketException;
import com.mrleonardos.codecore.api.net.Packet;
import com.mrleonardos.codecore.api.net.PacketContext;
import com.mrleonardos.codecore.internal.CoreBridge;

public final class AssetRequestPacket extends Packet {

    private String sha256;

    public AssetRequestPacket() {}

    public AssetRequestPacket(String sha256) {
        this.sha256 = sha256;
    }

    @Override
    public void write(CodeBuffer buffer) {
        Codec.writeString(buffer, sha256);
    }

    @Override
    public void read(CodeBuffer buffer) {
        sha256 = Codec.readString(buffer);
        if (!Sha256.isHex(sha256)) {
            throw new MalformedPacketException("Asset request carries no sha256");
        }
    }

    @Override
    public void handle(PacketContext context) {
        context.player()
            .ifPresent(player -> CoreBridge.assetRequest(player, sha256));
    }

    String sha256() {
        return sha256;
    }
}
