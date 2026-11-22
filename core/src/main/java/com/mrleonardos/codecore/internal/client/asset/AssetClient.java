package com.mrleonardos.codecore.internal.client.asset;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

import org.apache.logging.log4j.Logger;

import com.mrleonardos.codecore.api.asset.AssetFailure;
import com.mrleonardos.codecore.api.asset.AssetRef;
import com.mrleonardos.codecore.api.asset.Sha256;
import com.mrleonardos.codecore.api.client.asset.AssetCallback;
import com.mrleonardos.codecore.api.client.asset.ClientAssets;
import com.mrleonardos.codecore.api.util.Scheduler;
import com.mrleonardos.codecore.internal.AssetClientSink;
import com.mrleonardos.codecore.internal.asset.BlobCache;

public final class AssetClient implements ClientAssets, AssetClientSink {

    private final BlobCache cache;
    private final Consumer<String> requester;
    private final Executor worker;
    private final Scheduler scheduler;
    private final LongSupplier clock;
    private final LongSupplier timeoutMillis;
    private final Logger log;
    private final Map<String, Map<String, AssetRef>> namespaces = new HashMap<>();
    private final Map<String, Download> downloads = new HashMap<>();

    public AssetClient(BlobCache cache, Consumer<String> requester, Executor worker, Scheduler scheduler,
        LongSupplier clock, LongSupplier timeoutMillis, Logger log) {
        this.cache = cache;
        this.requester = requester;
        this.worker = worker;
        this.scheduler = scheduler;
        this.clock = clock;
        this.timeoutMillis = timeoutMillis;
        this.log = log;
    }

    @Override
    public boolean known(String sha256) {
        return find(sha256) != null;
    }

    @Override
    public void fetch(String sha256, AssetCallback callback) {
        AssetRef ref = find(sha256);
        if (ref == null) {
            callback.failed(AssetFailure.UNKNOWN);
            return;
        }
        Download existing = downloads.get(sha256);
        if (existing != null) {
            existing.callbacks.add(callback);
            return;
        }
        Download download = new Download(ref);
        download.callbacks.add(callback);
        downloads.put(sha256, download);
        worker.execute(() -> {
            byte[] cached = cache.read(sha256);
            scheduler.onClientThread(() -> afterLookup(download, cached));
        });
    }

    @Override
    public float progress(String sha256) {
        Download download = downloads.get(sha256);
        if (download == null || download.ref.size() == 0) {
            return 0.0F;
        }
        return Math.min(1.0F, download.receivedBytes / (float) download.ref.size());
    }

    @Override
    public byte[] cached(String sha256) {
        return cache.read(sha256);
    }

    @Override
    public String keep(byte[] data) throws IOException {
        return cache.put(data);
    }

    @Override
    public void manifest(String namespace, boolean reset, List<AssetRef> assets) {
        Map<String, AssetRef> known = reset ? null : namespaces.get(namespace);
        if (known == null) {
            known = new HashMap<>();
            namespaces.put(namespace, known);
        }
        for (AssetRef ref : assets) {
            known.put(ref.sha256(), ref);
        }
    }

    @Override
    public void chunk(String sha256, int index, int count, byte[] payload) {
        Download download = downloads.get(sha256);
        if (download == null || !download.requested || download.verifying) {
            return;
        }
        int size = download.ref.size();
        if (download.buffer == null) {
            if (index != 0 || count < 1) {
                fail(download, AssetFailure.CORRUPT);
                return;
            }
            download.buffer = new byte[size];
            download.count = count;
        }
        if (index != download.received || count != download.count
            || download.receivedBytes + payload.length > size) {
            fail(download, AssetFailure.CORRUPT);
            return;
        }
        System.arraycopy(payload, 0, download.buffer, download.receivedBytes, payload.length);
        download.receivedBytes += payload.length;
        download.received++;
        download.lastProgress = clock.getAsLong();
        if (download.received < download.count) {
            return;
        }
        if (download.receivedBytes != size) {
            fail(download, AssetFailure.CORRUPT);
            return;
        }
        byte[] complete = download.buffer;
        download.buffer = null;
        download.verifying = true;
        worker.execute(() -> verify(download, complete));
    }

    @Override
    public void refused(String sha256, AssetFailure reason) {
        Download download = downloads.get(sha256);
        if (download != null) {
            fail(download, reason);
        }
    }

    @Override
    public void tick() {
        if (downloads.isEmpty()) {
            return;
        }
        long now = clock.getAsLong();
        long timeout = timeoutMillis.getAsLong();
        List<Download> stalled = new ArrayList<>();
        for (Download download : downloads.values()) {
            if (download.requested && !download.verifying && now - download.lastProgress > timeout) {
                stalled.add(download);
            }
        }
        for (Download download : stalled) {
            fail(download, AssetFailure.TIMEOUT);
        }
    }

    @Override
    public void disconnected() {
        List<Download> pending = new ArrayList<>(downloads.values());
        downloads.clear();
        namespaces.clear();
        for (Download download : pending) {
            notifyFailed(download, AssetFailure.DISCONNECTED);
        }
    }

    private void afterLookup(Download download, byte[] cached) {
        if (downloads.get(download.ref.sha256()) != download) {
            return;
        }
        if (cached != null) {
            finish(download, cached);
            return;
        }
        download.requested = true;
        download.lastProgress = clock.getAsLong();
        requester.accept(download.ref.sha256());
    }

    private void verify(Download download, byte[] data) {
        if (!Sha256.hex(data)
            .equals(download.ref.sha256())) {
            scheduler.onClientThread(() -> fail(download, AssetFailure.CORRUPT));
            return;
        }
        try {
            cache.put(data);
        } catch (IOException unwritable) {
            log.warn("Asset {} is not cached: {}", download.ref.name(), unwritable.getMessage());
        }
        scheduler.onClientThread(() -> finish(download, data));
    }

    private void finish(Download download, byte[] data) {
        if (downloads.get(download.ref.sha256()) != download) {
            return;
        }
        downloads.remove(download.ref.sha256());
        for (AssetCallback callback : download.callbacks) {
            try {
                callback.ready(data);
            } catch (RuntimeException failure) {
                log.error("Asset callback for {} failed", download.ref.name(), failure);
            }
        }
    }

    private void fail(Download download, AssetFailure reason) {
        if (downloads.get(download.ref.sha256()) != download) {
            return;
        }
        downloads.remove(download.ref.sha256());
        if (reason == AssetFailure.CORRUPT) {
            log.warn("Asset {} ({}) arrived broken and was dropped", download.ref.name(), download.ref.sha256());
        }
        notifyFailed(download, reason);
    }

    private void notifyFailed(Download download, AssetFailure reason) {
        for (AssetCallback callback : download.callbacks) {
            try {
                callback.failed(reason);
            } catch (RuntimeException failure) {
                log.error("Asset callback for {} failed", download.ref.name(), failure);
            }
        }
    }

    private AssetRef find(String sha256) {
        for (Map<String, AssetRef> known : namespaces.values()) {
            AssetRef ref = known.get(sha256);
            if (ref != null) {
                return ref;
            }
        }
        return null;
    }

    private static final class Download {

        private final AssetRef ref;
        private final List<AssetCallback> callbacks = new ArrayList<>();
        private boolean requested;
        private boolean verifying;
        private byte[] buffer;
        private int count;
        private int received;
        private int receivedBytes;
        private long lastProgress;

        private Download(AssetRef ref) {
            this.ref = ref;
        }
    }
}
