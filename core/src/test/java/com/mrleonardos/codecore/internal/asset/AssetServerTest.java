package com.mrleonardos.codecore.internal.asset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.mrleonardos.codecore.api.actor.PlayerDirectory;
import com.mrleonardos.codecore.api.actor.PlayerRef;
import com.mrleonardos.codecore.api.asset.AssetFailure;
import com.mrleonardos.codecore.api.asset.AssetRef;
import com.mrleonardos.codecore.api.asset.AssetSource;
import com.mrleonardos.codecore.api.util.Scheduler;
import com.mrleonardos.codecore.internal.LogCapture;

class AssetServerTest {

    private static final Logger LOG = LogManager.getLogger(AssetServerTest.class);
    private static final PlayerRef STEVE = PlayerRef.of(UUID.randomUUID(), "Steve");

    private final AssetsSection settings = new AssetsSection();
    private final RecordingOutbox outbox = new RecordingOutbox();
    private final List<PlayerRef> online = new ArrayList<>(Collections.singletonList(STEVE));
    private final AtomicLong clock = new AtomicLong(1_000_000L);
    private final AssetServer server = new AssetServer(
        () -> settings,
        outbox,
        new Directory(online),
        new DirectScheduler(),
        Runnable::run,
        clock::get,
        LOG);

    @Test
    @DisplayName("игрок при входе получает манифест пачками, байты не уходят")
    void joinSendsTheManifestOnly() {
        MemorySource source = new MemorySource();
        for (int i = 0; i < AssetServer.MANIFEST_BATCH + 5; i++) {
            source.add("file" + i, new byte[] { (byte) i, 1 });
        }
        online.clear();
        server.publish("art", source);

        online.add(STEVE);
        server.joined(STEVE);

        assertEquals(Arrays.asList("manifest art reset 200", "manifest art 5"), outbox.calls);
    }

    @Test
    @DisplayName("перезагрузка набора рассылает новый манифест игрокам онлайн")
    void refreshBroadcastsTheNewManifest() {
        MemorySource source = new MemorySource();
        source.add("a.png", new byte[] { 1 });
        server.publish("art", source);
        outbox.calls.clear();

        source.add("b.png", new byte[] { 2 });
        server.refresh("art");

        assertEquals(Collections.singletonList("manifest art reset 2"), outbox.calls);
        assertThrows(IllegalStateException.class, () -> server.refresh("models"));
    }

    @Test
    @DisplayName("чужой хэш отклоняется, байты не уходят, в логе ник игрока")
    void unknownHashIsRefused() {
        server.publish("art", new MemorySource());
        outbox.calls.clear();
        LogCapture capture = LogCapture.attach(LOG);
        try {
            server.request(STEVE, sha('f'));
        } finally {
            capture.detach();
        }

        assertEquals(Collections.singletonList("refused " + sha('f') + " UNKNOWN"), outbox.calls);
        assertTrue(capture.text().contains("Steve"), capture.text());
    }

    @Test
    @DisplayName("файл уходит кусками не больше бюджета за тик и собирается в исходные байты")
    void fileGoesInChunksWithinTheTickBudget() {
        settings.chunkBytes = AssetsSection.MIN_CHUNK_BYTES;
        settings.chunksPerTickPerPlayer = 2;
        byte[] data = new byte[AssetsSection.MIN_CHUNK_BYTES * 3 + 10];
        Arrays.fill(data, (byte) 7);
        MemorySource source = new MemorySource();
        AssetRef ref = source.add("big.png", data);
        server.publish("art", source);
        outbox.calls.clear();

        server.request(STEVE, ref.sha256());
        server.tick();
        assertEquals(2, outbox.chunks.size(), "за первый тик ушло два куска");
        server.tick();
        server.tick();

        assertEquals(4, outbox.chunks.size());
        assertEquals(data.length, outbox.chunks.stream()
            .mapToInt(chunk -> chunk.length)
            .sum());
    }

    @Test
    @DisplayName("запросы сверх лимита в минуту ждут следующей минуты, а не отклоняются")
    void excessRequestsWaitForTheNextWindow() {
        settings.requestsPerMinute = 2;
        settings.maxConcurrentTransfersPerPlayer = 8;
        MemorySource source = new MemorySource();
        List<AssetRef> refs = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            refs.add(source.add("f" + i, new byte[] { (byte) i }));
        }
        server.publish("art", source);
        outbox.calls.clear();

        for (AssetRef ref : refs) {
            server.request(STEVE, ref.sha256());
        }
        server.tick();
        assertEquals(2, outbox.chunks.size(), "в первую минуту прошло два файла");
        assertTrue(outbox.calls.stream()
            .noneMatch(call -> call.startsWith("refused")), "лишний запрос не отклонён");

        clock.addAndGet(60_000L);
        server.tick();

        assertEquals(3, outbox.chunks.size(), "третий ушёл в следующую минуту");
    }

    @Test
    @DisplayName("одновременно передаётся не больше файлов, чем разрешено")
    void concurrentTransfersAreCapped() {
        settings.maxConcurrentTransfersPerPlayer = 1;
        settings.chunksPerTickPerPlayer = 32;
        MemorySource source = new MemorySource();
        AssetRef first = source.add("a", new byte[] { 1 });
        AssetRef second = source.add("b", new byte[] { 2 });
        server.publish("art", source);

        server.request(STEVE, first.sha256());
        server.request(STEVE, second.sha256());
        server.tick();
        assertEquals(1, outbox.chunks.size());
        server.tick();

        assertEquals(2, outbox.chunks.size());
    }

    @Test
    @DisplayName("сбой чтения источника уходит игроку отказом SERVER_ERROR")
    void readFailureIsReported() {
        MemorySource source = new MemorySource();
        AssetRef ref = source.add("broken.png", new byte[] { 1, 2 });
        source.broken = true;
        server.publish("art", source);
        outbox.calls.clear();

        server.request(STEVE, ref.sha256());
        server.tick();

        assertEquals(Collections.singletonList("refused " + ref.sha256() + " SERVER_ERROR"), outbox.calls);
    }

    @Test
    @DisplayName("вышедший игрок теряет свои передачи")
    void offlinePlayerLosesTransfers() {
        MemorySource source = new MemorySource();
        AssetRef ref = source.add("a", new byte[] { 1 });
        server.publish("art", source);
        server.request(STEVE, ref.sha256());

        online.clear();
        server.tick();
        online.add(STEVE);
        server.tick();

        assertTrue(outbox.chunks.isEmpty());
    }

    private static String sha(char digit) {
        char[] value = new char[64];
        Arrays.fill(value, digit);
        return new String(value);
    }

    private static final class MemorySource implements AssetSource {

        private final List<AssetRef> assets = new ArrayList<>();
        private final Map<String, byte[]> data = new HashMap<>();
        private boolean broken;

        AssetRef add(String name, byte[] bytes) {
            AssetRef ref = AssetRef.of(name, bytes);
            assets.add(ref);
            data.put(ref.sha256(), bytes);
            return ref;
        }

        @Override
        public List<AssetRef> assets() {
            return new ArrayList<>(assets);
        }

        @Override
        public byte[] read(String sha256) throws IOException {
            if (broken) {
                throw new IOException("disk is gone");
            }
            return data.get(sha256);
        }
    }

    private static final class RecordingOutbox implements AssetOutbox {

        private final List<String> calls = new ArrayList<>();
        private final List<byte[]> chunks = new ArrayList<>();

        @Override
        public void manifest(PlayerRef player, String namespace, boolean reset, List<AssetRef> assets) {
            calls.add("manifest " + namespace + (reset ? " reset " : " ") + assets.size());
        }

        @Override
        public void chunk(PlayerRef player, String sha256, int index, int count, byte[] payload) {
            chunks.add(payload);
        }

        @Override
        public void refused(PlayerRef player, String sha256, AssetFailure reason) {
            calls.add("refused " + sha256 + " " + reason);
        }
    }

    private static final class DirectScheduler implements Scheduler {

        @Override
        public void onMainThread(Runnable task) {
            task.run();
        }

        @Override
        public void afterTicks(int ticks, Runnable task) {
            task.run();
        }
    }

    private static final class Directory implements PlayerDirectory {

        private final List<PlayerRef> online;

        Directory(List<PlayerRef> online) {
            this.online = online;
        }

        @Override
        public Optional<PlayerRef> byName(String name) {
            return online.stream()
                .filter(player -> player.name()
                    .equals(name))
                .findFirst();
        }

        @Override
        public Optional<PlayerRef> byId(UUID id) {
            return online.stream()
                .filter(player -> player.id()
                    .equals(id))
                .findFirst();
        }

        @Override
        public List<PlayerRef> online() {
            return new ArrayList<>(online);
        }

        @Override
        public List<String> onlineNames() {
            List<String> names = new ArrayList<>();
            for (PlayerRef player : online) {
                names.add(player.name());
            }
            return names;
        }
    }
}
