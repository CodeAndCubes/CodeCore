package com.mrleonardos.codecore.platform.client.ui;

import com.mrleonardos.codecore.api.client.ui.render.Painter;
import com.mrleonardos.codecore.internal.client.ui.GlPainter;

public final class Painters {

    private static final GlPainter SCREEN = new GlPainter();

    private Painters() {}

    public static Painter screen() {
        return SCREEN;
    }
}
