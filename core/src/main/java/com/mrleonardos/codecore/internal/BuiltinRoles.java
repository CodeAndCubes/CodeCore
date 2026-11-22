package com.mrleonardos.codecore.internal;

import com.mrleonardos.codecore.api.adapter.AdapterRegistry;
import com.mrleonardos.codecore.internal.permission.BuiltinPermissions;
import com.mrleonardos.codecore.internal.permission.OperatorCheck;
import com.mrleonardos.codecore.internal.permission.PermissionRole;
import com.mrleonardos.codecore.internal.permission.adapter.LuckPermsAdapter;

/**
 * Роли и заявки, которые приносит само ядро.
 *
 * <p>
 * Права объявляет ядро, потому что реализация по умолчанию живёт здесь же. Мосты к чужим модам подаются
 * заявками рядом со встроенной: сами по себе они не подключаются, их выбирают именем в {@code [owners]}.
 */
public final class BuiltinRoles {

    private BuiltinRoles() {}

    public static void install(AdapterRegistry adapters, CoreSections sections, OperatorCheck operators) {
        adapters.declareRole(PermissionRole.spec(operators));
        adapters.offer(new BuiltinPermissions(sections.permissions(), operators));
        adapters.offer(new LuckPermsAdapter());
    }
}
