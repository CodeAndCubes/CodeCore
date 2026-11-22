package com.mrleonardos.codecore.internal.asset;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import java.util.regex.Pattern;

import org.apache.logging.log4j.Logger;

import com.mrleonardos.codecore.api.actor.PlayerDirectory;
import com.mrleonardos.codecore.api.actor.PlayerRef;
import com.mrleonardos.codecore.api.asset.AssetDelivery;
import com.mrleonardos.codecore.api.asset.AssetFailure;
import com.mrleonardos.codecore.api.asset.AssetRef;
import com.mrleonardos.codecore.api.asset.AssetSource;
import com.mrleonardos.codecore.api.asset.Sha256;
import com.mrleonardos.codecore.api.util.Scheduler;

public final class AssetServer implements AssetDelivery {

    public static final int MANIFEST_BATCH = 200;

    private static final long RATE_WINDOW_MILLIS = 60_000L;
    private static final Pattern NAMESPACE = Pattern.compile("[a-z0-9_.-]{1,64}");

    private final Supplier<AssetsSection> settings;
    private final AssetOutbox outbox;
    private final PlayerDirectory players;
    private final Scheduler scheduler;
    private final Executor reader;
    private final LongSupplier clock;
    private final Logger log;
    private final Map<String, Published> namespaces = new LinkedHashMap<>();
    private final Map<UUID, PlayerTransfers> transfers = new HashMap<>();

    public AssetServer(Supplier<AssetsSection> settings, AssetOutbox outbox, PlayerDirectory players,
        Scheduler scheduler, Executor reader, LongSupplier clock, Logger log) {
        this.settings = settings;
        this.outbox = outbox;
        this.players = players;
        this.scheduler = scheduler;
        this.reader = reader;
        this.clock = clock;
        this.log = log;
    }

    @Override
    public void publish(String namespace, AssetSource source) {
        if (namespace == null || !NAMESPACE.matcher(namespace)
            .matches()) {
            throw new IllegalArgumentException("Asset namespace must match " + NAMESPACE.pattern() + ": " + namespace);
        }
        if (source == null) {
            throw new IllegalArgumentException("Asset source of " + namespace + " must not be null");
        }
        Published published = new Published(source);
        namespaces.put(namespace, published);
        published.reload();
        broadcast(namespace, published.assets);
    }

    @Override
    public void refresh(String namespace) {
        Published published = namespaces.get(namespace);
        if (published == null) {
            throw new IllegalStateException("Asset namespace " + namespace + " is not published");
        }
        published.reload();
        broadcast(namespace, published.assets);
    }

    @Override
    public void withdraw(String namespace) {
        if (namespaces.remove(namespace) != null) {
            broadcast(namespace, Collections.<AssetRef>emptyList());
        }
    }

    public void joined(PlayerRef player) {
        for (Map.Entry<String, Published> entry : namespaces.entrySet()) {
            sendManifest(
                player,
                entry.getKey(),
                entry.getValue().assets);
        }
    }

    public void left(UUID player) {
        transfers.remove(player);
    }

    public void stop() {
        transfers.clear();
    }

    public void request(PlayerRef player, String sha256) {
        if (!Sha256.isHex(sha256)) {
            return;
        }
        if (find(sha256) == null) {
            log.warn("Player {} asked for asset {} that no mod published", player.name(), sha256);
            outbox.refused(player, sha256, AssetFailure.UNKNOWN);
            return;
        }
        PlayerTransfers state = transfers.get(player.id());
        if (state == null) {
            state = new PlayerTransfers();
            transfers.put(player.id(), state);
        }
        if (!state.tracked.add(sha256)) {
            return;
        }
        state.deferred.add(sha256);
        state.admit(clock.getAsLong());
    }

    public void tick() {
        if (transfers.isEmpty()) {
            return;
        }
        Map<UUID, PlayerRef> online = new HashMap<>();
        for (PlayerRef player : players.online()) {
            online.put(player.id(), player);
        }
        long now = clock.getAsLong();
        Iterator<Map.Entry<UUID, PlayerTransfers>> iterator = transfers.entrySet()
            .iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, PlayerTransfers> entry = iterator.next();
            PlayerRef player = online.get(entry.getKey());
            if (player == null) {
                iterator.remove();
                continue;
            }
            PlayerTransfers state = entry.getValue();
            state.admit(now);
            state.start();
            state.push(player);
        }
    }

    private void broadcast(String namespace, List<AssetRef> assets) {
        for (PlayerRef player : players.online()) {
            sendManifest(player, namespace, assets);
        }
    }

    private void sendManifest(PlayerRef player, String namespace, List<AssetRef> assets) {
        if (assets.isEmpty()) {
            outbox.manifest(player, namespace, true, Collections.<AssetRef>emptyList());
            return;
        }
        for (int from = 0; from < assets.size(); from += MANIFEST_BATCH) {
            int to = Math.min(assets.size(), from + MANIFEST_BATCH);
            outbox.manifest(player, namespace, from == 0, new ArrayList<>(assets.subList(from, to)));
        }
    }

    private Located find(String sha256) {
        for (Published published : namespaces.values()) {
            AssetRef ref = published.bySha.get(sha256);
            if (ref != null) {
                return new Located(published.source, ref);
            }
        }
        return null;
    }

    private static final class Published {

        private final AssetSource source;
        private List<AssetRef> assets = Collections.emptyList();
        private Map<String, AssetRef> bySha = Collections.emptyMap();

        private Published(AssetSource source) {
            this.source = source;
        }

        private void reload() {
            List<AssetRef> listed = new ArrayList<>(source.assets());
            Map<String, AssetRef> index = new HashMap<>();
            for (AssetRef ref : listed) {
                index.put(ref.sha256(), ref);
            }
            assets = Collections.unmodifiableList(listed);
            bySha = index;
        }
    }

    private static final class Located {

        private final AssetSource source;
        private final AssetRef ref;

        private Located(AssetSource source, AssetRef ref) {
            this.source = source;
            this.ref = ref;
        }
    }

    private final class PlayerTransfers {

        private final Deque<String> deferred = new ArrayDeque<>();
        private final Deque<String> pending = new ArrayDeque<>();
        private final Set<String> tracked = new HashSet<>();
        private final List<Transfer> active = new ArrayList<>();
        private long windowStart = Long.MIN_VALUE;
        private int windowCount;

        private void admit(long now) {
            if (windowStart == Long.MIN_VALUE || now - windowStart >= RATE_WINDOW_MILLIS) {
                windowStart = now;
                windowCount = 0;
            }
            int limit = settings.get()
                .requestsPerMinute();
            while (!deferred.isEmpty() && windowCount < limit) {
                pending.add(deferred.poll());
                windowCount++;
            }
        }

        private void start() {
            int limit = settings.get()
                .maxConcurrentTransfersPerPlayer();
            while (!pending.isEmpty() && active.size() < limit) {
                String sha256 = pending.poll();
                Located located = find(sha256);
                Transfer transfer = new Transfer(sha256);
                active.add(transfer);
                if (located == null) {
                    transfer.failure = AssetFailure.UNKNOWN;
                    continue;
                }
                reader.execute(() -> read(transfer, located));
            }
        }

        private void read(Transfer transfer, Located located) {
            byte[] data;
            try {
                data = located.source.read(transfer.sha256);
                if (data == null || data.length != located.ref.size()
                    || !Sha256.hex(data)
                        .equals(transfer.sha256)) {
                    log.warn(
                        "Asset {} ({}) read back with other bytes than published",
                        located.ref.name(),
                        transfer.sha256);
                    data = null;
                }
            } catch (Exception failure) {
                log.warn("Asset {} ({}) could not be read", located.ref.name(), transfer.sha256, failure);
                data = null;
            }
            byte[] result = data;
            scheduler.onServerThread(
                () -> transfer.complete(
                    result,
                    settings.get()
                        .chunkBytes()));
        }

        private void push(PlayerRef player) {
            int budget = settings.get()
                .chunksPerTickPerPlayer();
            Iterator<Transfer> iterator = active.iterator();
            while (iterator.hasNext()) {
                Transfer transfer = iterator.next();
                if (transfer.failure != null) {
                    outbox.refused(player, transfer.sha256, transfer.failure);
                    iterator.remove();
                    tracked.remove(transfer.sha256);
                    continue;
                }
                if (transfer.data == null) {
                    continue;
                }
                while (budget > 0 && transfer.next < transfer.count) {
                    int offset = transfer.next * transfer.chunkBytes;
                    int length = Math.min(transfer.chunkBytes, transfer.data.length - offset);
                    byte[] payload = new byte[length];
                    System.arraycopy(transfer.data, offset, payload, 0, length);
                    outbox.chunk(player, transfer.sha256, transfer.next, transfer.count, payload);
                    transfer.next++;
                    budget--;
                }
                if (transfer.next >= transfer.count) {
                    iterator.remove();
                    tracked.remove(transfer.sha256);
                }
                if (budget <= 0) {
                    return;
                }
            }
        }
    }

    private static final class Transfer {

        private final String sha256;
        private byte[] data;
        private AssetFailure failure;
        private int chunkBytes;
        private int count;
        private int next;

        private Transfer(String sha256) {
            this.sha256 = sha256;
        }

        private void complete(byte[] read, int chunkSize) {
            if (read == null) {
                failure = AssetFailure.SERVER_ERROR;
                return;
            }
            chunkBytes = chunkSize;
            count = Math.max(1, (read.length + chunkSize - 1) / chunkSize);
            data = read;
        }
    }
}
