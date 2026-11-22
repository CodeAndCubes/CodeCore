package com.mrleonardos.codecore.api.client.asset;

import java.io.IOException;

public interface ClientAssets {

    boolean known(String sha256);

    void fetch(String sha256, AssetCallback callback);

    float progress(String sha256);

    byte[] cached(String sha256);

    String keep(byte[] data) throws IOException;
}
