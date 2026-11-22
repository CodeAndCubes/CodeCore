package com.mrleonardos.codecore.internal;

import java.util.List;

import com.mrleonardos.codecore.api.asset.AssetFailure;
import com.mrleonardos.codecore.api.asset.AssetRef;

public interface AssetClientSink {

    void manifest(String namespace, boolean reset, List<AssetRef> assets);

    void chunk(String sha256, int index, int count, byte[] payload);

    void refused(String sha256, AssetFailure reason);

    void disconnected();

    void tick();
}
