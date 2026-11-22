package com.mrleonardos.codecore.internal;

import java.util.List;

import com.mrleonardos.codecore.api.actor.PlayerRef;
import com.mrleonardos.codecore.api.asset.AssetFailure;
import com.mrleonardos.codecore.api.asset.AssetRef;
import com.mrleonardos.codecore.api.avatar.AvatarConfig;
import com.mrleonardos.codecore.internal.asset.AssetServer;

/**
 * Связь общего кода с клиентской половиной.
 *
 * <p>
 * Пакеты общие для обеих сторон, а применяет их клиент. Ссылаться из пакета на клиентский класс нельзя:
 * в серверном jar его нет. Поэтому обработчик обращается сюда, а клиент при запуске подставляет свою
 * реализацию.
 */
public final class CoreBridge {

    private static AvatarConfigSink avatars;
    private static ActionBarSink actionBar;
    private static AssetServer assetServer;
    private static AssetClientSink assetClient;

    private CoreBridge() {}

    public static void avatars(AvatarConfigSink sink) {
        avatars = sink;
    }

    public static void actionBar(ActionBarSink sink) {
        actionBar = sink;
    }

    /** Применить присланную сервером настройку аватаров; на сервере вызов ничего не делает. */
    public static void applyAvatars(AvatarConfig config) {
        if (avatars != null) {
            avatars.apply(config);
        }
    }

    /** Показать строку над хотбаром; на сервере вызов ничего не делает. */
    public static void showActionBar(String text, int seconds) {
        if (actionBar != null) {
            actionBar.show(text, seconds);
        }
    }

    public static void assetServer(AssetServer server) {
        assetServer = server;
    }

    public static void assetClient(AssetClientSink sink) {
        assetClient = sink;
    }

    public static void assetRequest(PlayerRef player, String sha256) {
        if (assetServer != null) {
            assetServer.request(player, sha256);
        }
    }

    public static void assetManifest(String namespace, boolean reset, List<AssetRef> assets) {
        if (assetClient != null) {
            assetClient.manifest(namespace, reset, assets);
        }
    }

    public static void assetChunk(String sha256, int index, int count, byte[] payload) {
        if (assetClient != null) {
            assetClient.chunk(sha256, index, count, payload);
        }
    }

    public static void assetRefused(String sha256, AssetFailure reason) {
        if (assetClient != null) {
            assetClient.refused(sha256, reason);
        }
    }
}
