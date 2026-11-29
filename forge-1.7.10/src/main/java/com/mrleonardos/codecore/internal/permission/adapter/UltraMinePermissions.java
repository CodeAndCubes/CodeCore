package com.mrleonardos.codecore.internal.permission.adapter;

import java.lang.reflect.Method;
import java.util.UUID;

import com.mrleonardos.codecore.api.command.CommandSender;
import com.mrleonardos.codecore.api.command.SenderKind;
import com.mrleonardos.codecore.api.service.PermissionService;
import com.mrleonardos.codecore.platform.PlayerNames;

/**
 * Права из ядра UltraMine.
 *
 * <p>
 * Новое ядро ({@code ultramine_core}) держит права сервисом {@code org.ultramine.core.permissions.Permissions}, и
 * его провайдера подменяет мод прав сервера. Старое ядро отвечало классом {@code PermissionHandler}. Адаптер
 * берёт сервис, а без него старый класс. Оба спрашиваются строковыми методами по нику: так ответ не зависит от
 * того, какими именами собран сервер. Спрашивать по идентификатору UltraMine не умеет, поэтому ник берётся из
 * {@link PlayerNames}: сначала у тех, кто в сети, потом из кэша профилей сервера.
 */
final class UltraMinePermissions implements PermissionService {

    private static final String SERVICES = "org.ultramine.core.service.ServiceBytecodeAdapter";
    private static final String PROVIDE_SERVICE = "provideService";
    private static final String PERMISSIONS_SERVICE = "org.ultramine.core.permissions.Permissions";
    private static final String HAS = "has";
    private static final String HANDLER = "org.ultramine.server.PermissionHandler";
    private static final String GET_INSTANCE = "getInstance";
    private static final String HAS_GLOBALLY = "hasGlobally";
    private static final String GET_META = "getMeta";
    private static final String GROUP_META = "group";
    private static final String GLOBAL_WORLD = "";
    private static final String NO_GROUP = "";

    private final Object target;
    private final Method has;
    private final boolean hasTakesWorld;
    private final Method getMeta;

    private UltraMinePermissions(Object target, Method has, boolean hasTakesWorld, Method getMeta) {
        this.target = target;
        this.has = has;
        this.hasTakesWorld = hasTakesWorld;
        this.getMeta = getMeta;
    }

    /** Адаптер или {@code null}, если UltraMine на этом сервере нет. */
    static UltraMinePermissions create() {
        UltraMinePermissions service = fromService();
        return service != null ? service : fromHandler();
    }

    static UltraMinePermissions fromService() {
        Class<?> services = Reflected.type(SERVICES);
        Class<?> permissions = Reflected.type(PERMISSIONS_SERVICE);
        if (services == null || permissions == null) {
            return null;
        }

        Method provide = Reflected.method(services, PROVIDE_SERVICE, Class.class);
        Method check = Reflected.method(permissions, HAS, String.class, String.class, String.class);
        Method meta = Reflected.method(permissions, GET_META, String.class, String.class, String.class);
        if (provide == null || check == null || meta == null) {
            return null;
        }

        Object service = Reflected.call(provide, null, permissions);
        return service == null ? null : new UltraMinePermissions(service, check, true, meta);
    }

    static UltraMinePermissions fromHandler() {
        Class<?> type = Reflected.type(HANDLER);
        if (type == null) {
            return null;
        }

        Method instance = Reflected.method(type, GET_INSTANCE);
        Method check = Reflected.method(type, HAS_GLOBALLY, String.class, String.class);
        Method meta = Reflected.method(type, GET_META, String.class, String.class, String.class);
        if (instance == null || check == null || meta == null) {
            return null;
        }

        Object handler = Reflected.call(instance, null);
        return handler == null ? null : new UltraMinePermissions(handler, check, false, meta);
    }

    @Override
    public boolean has(UUID player, String node) {
        String name = nameOf(player);
        return name != null && hasByName(name, node);
    }

    @Override
    public boolean has(CommandSender sender, String node) {
        if (sender.kind() != SenderKind.PLAYER) {
            return true;
        }
        return hasByName(sender.name(), node);
    }

    @Override
    public String group(UUID player) {
        return meta(player, GROUP_META, NO_GROUP);
    }

    @Override
    public String meta(UUID player, String key, String fallback) {
        String name = nameOf(player);
        if (name == null) {
            return fallback;
        }
        return metaByName(name, key, fallback);
    }

    String metaByName(String name, String key, String fallback) {
        return Reflected.text(Reflected.call(getMeta, target, GLOBAL_WORLD, name, key), fallback);
    }

    private boolean hasByName(String name, String node) {
        Object answer = hasTakesWorld ? Reflected.call(has, target, GLOBAL_WORLD, name, node)
            : Reflected.call(has, target, name, node);
        return Reflected.flag(answer);
    }

    private static String nameOf(UUID player) {
        return PlayerNames.byId(player);
    }
}
