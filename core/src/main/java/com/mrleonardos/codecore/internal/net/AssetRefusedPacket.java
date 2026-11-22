package com.mrleonardos.codecore.internal.net;

import com.mrleonardos.codecore.api.asset.AssetFailure;
import com.mrleonardos.codecore.api.net.Codec;
import com.mrleonardos.codecore.api.net.CodeBuffer;
import com.mrleonardos.codecore.api.net.Packet;
import com.mrleonardos.codecore.api.net.PacketContext;
import com.mrleonardos.codecore.internal.CoreBridge;

public final class AssetRefusedPacket extends Packet {

    private String sha256;
    private AssetFailure reason;

    public AssetRefusedPacket() {}

    public AssetRefusedPacket(String sha256, AssetFailure reason) {
        this.sha256 = sha256;
        this.reason = reason;
    }

    @Override
    public void write(CodeBuffer buffer) {
        Codec.writeString(buffer, sha256);
        Codec.writeEnum(buffer, reason);
    }

    @Override
    public void read(CodeBuffer buffer) {
        sha256 = Codec.readString(buffer);
        reason = Codec.readEnum(buffer, AssetFailure.class);
    }

    @Override
    public void handle(PacketContext context) {
        CoreBridge.assetRefused(sha256, reason);
    }

    String sha256() {
        return sha256;
    }

    AssetFailure reason() {
        return reason;
    }
}
