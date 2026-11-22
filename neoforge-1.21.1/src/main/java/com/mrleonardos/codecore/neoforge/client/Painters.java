package com.mrleonardos.codecore.neoforge.client;

import net.minecraft.client.gui.GuiGraphics;

import com.mrleonardos.codecore.api.client.ui.render.Painter;

public final class Painters {

    private Painters() {}

    public static Painter of(GuiGraphics graphics) {
        return new NeoPainter(graphics);
    }
}
