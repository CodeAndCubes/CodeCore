package com.mrleonardos.codecore.api.asset;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DirectoryAssetSourceTest {

    @TempDir
    Path root;

    @Test
    @DisplayName("файлы каталога становятся ссылками с путём через косую черту и читаются по хэшу")
    void filesBecomeReferences() throws IOException {
        Files.createDirectories(root.resolve("wings"));
        byte[] model = { 1, 2, 3 };
        Files.write(root.resolve("wings/model.json"), model);

        DirectoryAssetSource source = DirectoryAssetSource.of(root);

        assertEquals(1, source.assets()
            .size());
        AssetRef ref = source.assets()
            .get(0);
        assertEquals("wings/model.json", ref.name());
        assertEquals(3, ref.size());
        assertArrayEquals(model, source.read(ref.sha256()));
    }

    @Test
    @DisplayName("файл, изменённый после обхода, не отдаётся под старым хэшем")
    void changedFileIsRefused() throws IOException {
        Path file = root.resolve("a.png");
        Files.write(file, new byte[] { 1 });
        DirectoryAssetSource source = DirectoryAssetSource.of(root);
        String sha256 = source.assets()
            .get(0)
            .sha256();

        Files.write(file, new byte[] { 2 });

        assertThrows(IOException.class, () -> source.read(sha256));
        source.rescan();
        assertTrue(source.assets()
            .stream()
            .noneMatch(ref -> ref.sha256()
                .equals(sha256)));
    }

    @Test
    @DisplayName("отсутствующий каталог даёт пустой набор, а не ошибку")
    void missingDirectoryIsEmpty() throws IOException {
        assertTrue(DirectoryAssetSource.of(root.resolve("nothing"))
            .assets()
            .isEmpty());
    }
}
