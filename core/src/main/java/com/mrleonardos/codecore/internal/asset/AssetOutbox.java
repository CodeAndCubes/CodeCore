package com.mrleonardos.codecore.internal.asset;

import java.util.List;

import com.mrleonardos.codecore.api.actor.PlayerRef;
import com.mrleonardos.codecore.api.asset.AssetFailure;
import com.mrleonardos.codecore.api.asset.AssetRef;

public interface AssetOutbox {

    void manifest(PlayerRef player, String namespace, boolean reset, List<AssetRef> assets);

    void chunk(PlayerRef player, String sha256, int index, int count, byte[] payload);

    void refused(PlayerRef player, String sha256, AssetFailure reason);
}
