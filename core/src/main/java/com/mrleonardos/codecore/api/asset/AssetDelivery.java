package com.mrleonardos.codecore.api.asset;

public interface AssetDelivery {

    void publish(String namespace, AssetSource source);

    void refresh(String namespace);

    void withdraw(String namespace);
}
