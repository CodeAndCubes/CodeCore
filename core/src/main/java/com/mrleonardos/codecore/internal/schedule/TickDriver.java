package com.mrleonardos.codecore.internal.schedule;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Крутит очереди главного потока: серверную в конце серверного тика, клиентскую в конце клиентского. Конец
 * тика сообщает адаптер версии.
 *
 * <p>
 * Здесь же видно, идёт ли тик вообще. Это нужно слою баз: держать тик запросом к базе нельзя, а вот
 * подъём при старте и запись при остановке блокируют поток, в котором тика ещё (или уже) нет.
 */
public final class TickDriver {

    private final MainThreadQueue server;
    private final MainThreadQueue client;

    private final List<Runnable> serverListeners = new CopyOnWriteArrayList<>();
    private final List<Runnable> clientListeners = new CopyOnWriteArrayList<>();

    private volatile boolean ticking;

    public TickDriver(MainThreadQueue server, MainThreadQueue client) {
        this.server = server;
        this.client = client;
    }

    public void serverTickEnded() {
        ticking = true;
        server.drain();
        for (Runnable listener : serverListeners) {
            listener.run();
        }
    }

    public void onServerTick(Runnable listener) {
        serverListeners.add(listener);
    }

    public void onClientTick(Runnable listener) {
        clientListeners.add(listener);
    }

    /** Идёт ли серверный тик прямо сейчас: между первым тиком и остановкой сервера. */
    public boolean ticking() {
        return ticking;
    }

    /** Сервер остановился: тика больше нет, и блокировать главный поток снова можно. */
    public void stopped() {
        ticking = false;
    }

    public void clientTickEnded() {
        client.drain();
        for (Runnable listener : clientListeners) {
            listener.run();
        }
    }
}
