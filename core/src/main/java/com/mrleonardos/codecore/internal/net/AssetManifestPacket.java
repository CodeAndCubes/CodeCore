package com.mrleonardos.codecore.internal.net;

import java.util.ArrayList;
import java.util.List;

import com.mrleonardos.codecore.api.asset.AssetRef;
import com.mrleonardos.codecore.api.net.Codec;
import com.mrleonardos.codecore.api.net.CodeBuffer;
import com.mrleonardos.codecore.api.net.MalformedPacketException;
import com.mrleonardos.codecore.api.net.Packet;
import com.mrleonardos.codecore.api.net.PacketContext;
import com.mrleonardos.codecore.internal.CoreBridge;

public final class AssetManifestPacket extends Packet {

    private String namespace;
    private boolean reset;
    private List<AssetRef> assets;

    public AssetManifestPacket() {}

    public AssetManifestPacket(String namespace, boolean reset, List<AssetRef> assets) {
        this.namespace = namespace;
        this.reset = reset;
        this.assets = assets;
    }

    @Override
    public void write(CodeBuffer buffer) {
        Codec.writeString(buffer, namespace);
        buffer.writeBoolean(reset);
        Codec.writeSize(buffer, assets.size());
        for (AssetRef ref : assets) {
            Codec.writeString(buffer, ref.name());
            Codec.writeString(buffer, ref.sha256());
            buffer.writeInt(ref.size());
        }
    }

    @Override
    public void read(CodeBuffer buffer) {
        namespace = Codec.readString(buffer);
        reset = buffer.readBoolean();
        int count = Codec.readSize(buffer);
        assets = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            String name = Codec.readString(buffer);
            String sha256 = Codec.readString(buffer);
            int size = buffer.readInt();
            try {
                assets.add(AssetRef.of(name, sha256, size));
            } catch (IllegalArgumentException malformed) {
                throw new MalformedPacketException(malformed.getMessage());
            }
        }
    }

    @Override
    public void handle(PacketContext context) {
        CoreBridge.assetManifest(namespace, reset, assets);
    }

    String namespace() {
        return namespace;
    }

    boolean reset() {
        return reset;
    }

    List<AssetRef> assets() {
        return assets;
    }
}
