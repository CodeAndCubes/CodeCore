package org.ultramine.core.service;

import java.util.HashMap;
import java.util.Map;

import org.ultramine.core.permissions.Permissions;

public final class ServiceBytecodeAdapter {

    private static final Map<String, Boolean> PERMISSIONS = new HashMap<>();
    private static final Map<String, String> META = new HashMap<>();
    private static final Permissions SERVICE = new Permissions() {

        @Override
        public boolean has(String world, String player, String permission) {
            return PERMISSIONS.containsKey(key(player, permission));
        }

        @Override
        public String getMeta(String world, String player, String key) {
            String value = META.get(key(player, key));
            return value == null ? "" : value;
        }
    };

    private ServiceBytecodeAdapter() {}

    public static Object provideService(Class<?> serviceClass) {
        return serviceClass == Permissions.class ? SERVICE : null;
    }

    public static void allow(String player, String permission) {
        PERMISSIONS.put(key(player, permission), Boolean.TRUE);
    }

    public static void meta(String player, String key, String value) {
        META.put(key(player, key), value);
    }

    private static String key(String player, String suffix) {
        return player + "/" + suffix;
    }
}
