package com.mrleonardos.codecore.api.asset;

import java.util.Objects;

public final class AssetRef {

    public static final int MAX_NAME_LENGTH = 256;
    public static final int MAX_SIZE = 64 * 1024 * 1024;

    private final String name;
    private final String sha256;
    private final int size;

    private AssetRef(String name, String sha256, int size) {
        this.name = name;
        this.sha256 = sha256;
        this.size = size;
    }

    public static AssetRef of(String name, String sha256, int size) {
        if (name == null || name.isEmpty() || name.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException("Asset name must be 1.." + MAX_NAME_LENGTH + " characters: " + name);
        }
        if (!Sha256.isHex(sha256)) {
            throw new IllegalArgumentException("Asset " + name + " has no valid sha256: " + sha256);
        }
        if (size < 0 || size > MAX_SIZE) {
            throw new IllegalArgumentException("Asset " + name + " size " + size + " is outside 0.." + MAX_SIZE);
        }
        return new AssetRef(name, sha256, size);
    }

    public static AssetRef of(String name, byte[] data) {
        return of(name, Sha256.hex(data), data.length);
    }

    public String name() {
        return name;
    }

    public String sha256() {
        return sha256;
    }

    public int size() {
        return size;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof AssetRef)) {
            return false;
        }
        AssetRef that = (AssetRef) other;
        return size == that.size && name.equals(that.name) && sha256.equals(that.sha256);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, sha256, size);
    }
}
