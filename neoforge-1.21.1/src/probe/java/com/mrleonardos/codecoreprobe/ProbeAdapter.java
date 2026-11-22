package com.mrleonardos.codecoreprobe;

import java.util.Collections;
import java.util.Set;

import com.mrleonardos.codecore.api.adapter.RoleAdapter;
import com.mrleonardos.codecore.api.adapter.RoleCapability;
import com.mrleonardos.codecore.api.adapter.RoleOwnerKind;
import com.mrleonardos.codecore.api.adapter.RoleServices;

final class ProbeAdapter implements RoleAdapter {

    static final String ROLE = "probe";

    @Override
    public String role() {
        return ROLE;
    }

    @Override
    public String name() {
        return ProbeMod.MODID;
    }

    @Override
    public RoleOwnerKind kind() {
        return RoleOwnerKind.MOD;
    }

    @Override
    public boolean available() {
        return true;
    }

    @Override
    public Set<RoleCapability> capabilities() {
        return Collections.emptySet();
    }

    @Override
    public RoleServices create() {
        return RoleServices.builder()
            .add(ProbeGreeting.class, () -> "probe service answers")
            .build();
    }
}
