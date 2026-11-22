package com.mrleonardos.codecore.api.client.asset;

import com.mrleonardos.codecore.api.asset.AssetFailure;

public interface AssetCallback {

    void ready(byte[] data);

    void failed(AssetFailure reason);
}
