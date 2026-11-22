package com.mrleonardos.codecore.api.asset;

import java.io.IOException;
import java.util.List;

public interface AssetSource {

    List<AssetRef> assets();

    byte[] read(String sha256) throws IOException;
}
