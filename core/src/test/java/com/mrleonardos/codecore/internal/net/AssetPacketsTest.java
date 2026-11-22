package com.mrleonardos.codecore.internal.net;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Collections;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.mrleonardos.codecore.api.asset.AssetFailure;
import com.mrleonardos.codecore.api.asset.AssetRef;
import com.mrleonardos.codecore.api.net.ArrayBuffer;
import com.mrleonardos.codecore.api.net.Codec;
import com.mrleonardos.codecore.api.net.MalformedPacketException;
import com.mrleonardos.codecore.api.net.NetLimits;
import com.mrleonardos.codecore.internal.asset.AssetServer;

class AssetPacketsTest {

    private static final AssetRef REF = AssetRef.of("art/a.png", new byte[] { 1, 2, 3 });

    @Test
    @DisplayName("манифест доезжает теми же ссылками")
    void manifestRoundTrips() {
        ArrayBuffer buffer = new ArrayBuffer();
        new AssetManifestPacket("art", true, Arrays.asList(REF, AssetRef.of("b", new byte[0]))).write(buffer);

        AssetManifestPacket read = new AssetManifestPacket();
        read.read(buffer);

        assertEquals("art", read.namespace());
        assertTrue(read.reset());
        assertEquals(Arrays.asList(REF, AssetRef.of("b", new byte[0])), read.assets());
    }

    @Test
    @DisplayName("манифест с выдуманным размером или хэшем отвергается при разборе")
    void manifestWithForgedEntryIsMalformed() {
        ArrayBuffer buffer = new ArrayBuffer();
        Codec.writeString(buffer, "art");
        buffer.writeBoolean(true);
        Codec.writeSize(buffer, 1);
        Codec.writeString(buffer, "huge.png");
        Codec.writeString(buffer, REF.sha256());
        buffer.writeInt(Integer.MAX_VALUE);

        assertThrows(MalformedPacketException.class, () -> new AssetManifestPacket().read(buffer));
    }

    @Test
    @DisplayName("кусок доезжает целиком, а заголовок не по порядку отвергается")
    void chunkRoundTripsAndChecksItsHeader() {
        ArrayBuffer buffer = new ArrayBuffer();
        new AssetChunkPacket(REF.sha256(), 1, 3, new byte[] { 9, 8 }).write(buffer);
        AssetChunkPacket read = new AssetChunkPacket();
        read.read(buffer);

        assertEquals(REF.sha256(), read.sha256());
        assertEquals(1, read.index());
        assertEquals(3, read.count());
        assertArrayEquals(new byte[] { 9, 8 }, read.payload());

        ArrayBuffer forged = new ArrayBuffer();
        new AssetChunkPacket(REF.sha256(), 3, 3, new byte[0]).write(forged);
        assertThrows(MalformedPacketException.class, () -> new AssetChunkPacket().read(forged));
    }

    @Test
    @DisplayName("запрос и отказ доезжают, запрос без хэша отвергается")
    void requestAndRefusalRoundTrip() {
        ArrayBuffer buffer = new ArrayBuffer();
        new AssetRequestPacket(REF.sha256()).write(buffer);
        AssetRequestPacket request = new AssetRequestPacket();
        request.read(buffer);
        assertEquals(REF.sha256(), request.sha256());

        ArrayBuffer refusal = new ArrayBuffer();
        new AssetRefusedPacket(REF.sha256(), AssetFailure.UNKNOWN).write(refusal);
        AssetRefusedPacket refused = new AssetRefusedPacket();
        refused.read(refusal);
        assertEquals(AssetFailure.UNKNOWN, refused.reason());

        ArrayBuffer forged = new ArrayBuffer();
        new AssetRequestPacket("../../etc").write(forged);
        assertThrows(MalformedPacketException.class, () -> new AssetRequestPacket().read(forged));
    }

    @Test
    @DisplayName("пачка манифеста помещается в лимит коллекции канала")
    void manifestBatchFitsTheCollectionLimit() {
        assertTrue(AssetServer.MANIFEST_BATCH <= NetLimits.MAX_COLLECTION_SIZE);
        assertEquals(Collections.emptyList(), new AssetManifestPacket("art", true, Collections.emptyList()).assets());
    }
}
