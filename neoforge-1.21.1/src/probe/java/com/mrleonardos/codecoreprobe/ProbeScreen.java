package com.mrleonardos.codecoreprobe;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import com.mrleonardos.codecore.api.client.ui.render.Draw;
import com.mrleonardos.codecore.api.client.ui.render.Painter;
import com.mrleonardos.codecore.api.client.ui.theme.Theme;
import com.mrleonardos.codecore.neoforge.client.Painters;

final class ProbeScreen extends Screen {

    private final String pong;

    ProbeScreen(String pong) {
        super(Component.literal("CodeCore probe"));
        this.pong = pong;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        Painter painter = Painters.of(graphics);
        Draw.shadow(painter, 20, 20, 300, 90, 4, 0.5F);
        Draw.roundedRect(painter, 20, 20, 300, 90, 4, Theme.SURFACE, 0.95F);
        Draw.outline(painter, 20, 20, 300, 90, Theme.OUTLINE | 0xFF000000);
        try (Painter.Scope shifted = painter.push()) {
            painter.translate(30, 30, 0);
            painter.text("CodeCore Painter на NeoForge 1.21.1", 0, 0, 0xFFFFFFFF);
            painter.text(pong, 0, painter.lineHeight() + 4, 0xFF9AD0FF);
        }
        try (Painter.Scope clipped = Draw.clip(painter, 30, 70, 120, 80)) {
            Draw.rect(painter, 20, 60, 300, 90, 0xFF4CAF50);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
