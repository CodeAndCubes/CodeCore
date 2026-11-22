package com.mrleonardos.codecore.internal.net;

import java.util.List;

import com.mrleonardos.codecore.api.actor.PlayerRef;
import com.mrleonardos.codecore.api.asset.AssetFailure;
import com.mrleonardos.codecore.api.asset.AssetRef;
import com.mrleonardos.codecore.internal.asset.AssetOutbox;

public final class ChannelAssetOutbox implements AssetOutbox {

    @Override
    public void manifest(PlayerRef player, String namespace, boolean reset, List<AssetRef> assets) {
        CorePackets.channel()
            .toPlayer(new AssetManifestPacket(namespace, reset, assets), player);
    }

    @Override
    public void chunk(PlayerRef player, String sha256, int index, int count, byte[] payload) {
        CorePackets.channel()
            .toPlayer(new AssetChunkPacket(sha256, index, count, payload), player);
    }

    @Override
    public void refused(PlayerRef player, String sha256, AssetFailure reason) {
        CorePackets.channel()
            .toPlayer(new AssetRefusedPacket(sha256, reason), player);
    }
}
