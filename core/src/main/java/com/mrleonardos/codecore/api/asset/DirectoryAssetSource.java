package com.mrleonardos.codecore.api.asset;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class DirectoryAssetSource implements AssetSource {

    private final Path root;
    private volatile Map<String, Path> files = Collections.emptyMap();
    private volatile List<AssetRef> assets = Collections.emptyList();

    private DirectoryAssetSource(Path root) {
        this.root = root;
    }

    public static DirectoryAssetSource of(Path root) throws IOException {
        DirectoryAssetSource source = new DirectoryAssetSource(root);
        source.rescan();
        return source;
    }

    public void rescan() throws IOException {
        Map<String, Path> scannedFiles = new HashMap<>();
        List<AssetRef> scannedAssets = new ArrayList<>();
        if (Files.isDirectory(root)) {
            List<Path> listed;
            try (Stream<Path> walked = Files.walk(root)) {
                listed = walked.filter(Files::isRegularFile)
                    .sorted()
                    .collect(Collectors.toList());
            }
            for (Path file : listed) {
                long length = Files.size(file);
                if (length > AssetRef.MAX_SIZE) {
                    throw new IOException("Asset " + file + " is larger than " + AssetRef.MAX_SIZE + " bytes");
                }
                byte[] data = Files.readAllBytes(file);
                String name = root.relativize(file)
                    .toString()
                    .replace('\\', '/');
                AssetRef ref = AssetRef.of(name, data);
                scannedAssets.add(ref);
                scannedFiles.put(ref.sha256(), file);
            }
        }
        files = Collections.unmodifiableMap(scannedFiles);
        assets = Collections.unmodifiableList(scannedAssets);
    }

    @Override
    public List<AssetRef> assets() {
        return assets;
    }

    @Override
    public byte[] read(String sha256) throws IOException {
        Path file = files.get(sha256);
        if (file == null) {
            throw new IOException("No asset with sha256 " + sha256 + " under " + root);
        }
        byte[] data = Files.readAllBytes(file);
        if (!Sha256.hex(data)
            .equals(sha256)) {
            throw new IOException("Asset " + file + " changed on disk since the last scan");
        }
        return data;
    }
}
