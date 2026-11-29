package org.ultramine.core.permissions;

public interface Permissions {

    boolean has(String world, String player, String permission);

    String getMeta(String world, String player, String key);
}
