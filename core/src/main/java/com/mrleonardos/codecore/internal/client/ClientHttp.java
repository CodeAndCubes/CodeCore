package com.mrleonardos.codecore.internal.client;

import java.io.IOException;

import com.mrleonardos.codecore.api.client.image.ImageLimits;
import com.mrleonardos.codecore.api.http.HostPolicy;
import com.mrleonardos.codecore.api.http.HttpConnections;

/**
 * Сетевые ответы клиента с пределами из секции {@code [images]}.
 *
 * <p>
 * Картина и аватар ходят в сеть одинаково: одна секция задаёт и ожидания, и допустимые адреса. Здесь
 * пределы превращаются в политику адресов и уходят в общий конвейер чтения, поэтому клиентской стороне
 * не нужен свой код протокола.
 */
public final class ClientHttp {

    private ClientHttp() {}

    public static byte[] read(String address, int maxBytes, String accept) throws IOException {
        ImageLimits limits = ImageLimits.current();
        HostPolicy policy = HostPolicy.of(limits.blockPrivateNetworks(), limits.allowedHosts());
        return HttpConnections
            .read(address, policy, maxBytes, accept, limits.connectTimeoutMs(), limits.readTimeoutMs());
    }
}
