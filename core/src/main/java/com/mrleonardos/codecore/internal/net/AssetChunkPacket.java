package com.mrleonardos.codecore.internal.net;

import com.mrleonardos.codecore.api.asset.Sha256;
import com.mrleonardos.codecore.api.net.Codec;
import com.mrleonardos.codecore.api.net.CodeBuffer;
import com.mrleonardos.codecore.api.net.MalformedPacketException;
import com.mrleonardos.codecore.api.net.Packet;
import com.mrleonardos.codecore.api.net.PacketContext;
import com.mrleonardos.codecore.internal.CoreBridge;

public final class AssetChunkPacket extends Packet {

    private String sha256;
    private int index;
    private int count;
    private byte[] payload;

    public AssetChunkPacket() {}

    public AssetChunkPacket(String sha256, int index, int count, byte[] payload) {
        this.sha256 = sha256;
        this.index = index;
        this.count = count;
        this.payload = payload;
    }

    @Override
    public void write(CodeBuffer buffer) {
        Codec.writeString(buffer, sha256);
        buffer.writeInt(index);
        buffer.writeInt(count);
        Codec.writeBlob(buffer, payload);
    }

    @Override
    public void read(CodeBuffer buffer) {
        sha256 = Codec.readString(buffer);
        index = buffer.readInt();
        count = buffer.readInt();
        payload = Codec.readBlob(buffer);
        if (!Sha256.isHex(sha256) || index < 0 || count < 1 || index >= count) {
            throw new MalformedPacketException("Asset chunk header is malformed");
        }
    }

    @Override
    public void handle(PacketContext context) {
        CoreBridge.assetChunk(sha256, index, count, payload);
    }

    String sha256() {
        return sha256;
    }

    int index() {
        return index;
    }

    int count() {
        return count;
    }

    byte[] payload() {
        return payload;
    }
}
