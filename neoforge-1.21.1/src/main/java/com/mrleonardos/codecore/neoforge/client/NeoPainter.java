package com.mrleonardos.codecore.neoforge.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import com.mrleonardos.codecore.api.client.image.ImageHandle;
import com.mrleonardos.codecore.api.client.ui.render.Painter;

final class NeoPainter implements Painter {

    private final GuiGraphics graphics;

    NeoPainter(GuiGraphics graphics) {
        this.graphics = graphics;
    }

    @Override
    public int textWidth(String text) {
        return font().width(text);
    }

    @Override
    public int lineHeight() {
        return font().lineHeight;
    }

    @Override
    public void text(String text, int x, int y, int argb) {
        graphics.drawString(font(), text, x, y, argb, false);
    }

    @Override
    public void rect(int left, int top, int right, int bottom, int argb) {
        graphics.fill(left, top, right, bottom, argb);
    }

    @Override
    public void image(ImageHandle image, int x, int y, int width, int height, float alpha) {}

    @Override
    public boolean head(String playerName, int x, int y, int size, float alpha) {
        return false;
    }

    @Override
    public boolean blur(int left, int top, int right, int bottom, float strength) {
        return false;
    }

    @Override
    public boolean blurAvailable() {
        return false;
    }

    @Override
    public Scope clip(int left, int top, int right, int bottom) {
        graphics.enableScissor(left, top, right, bottom);
        return graphics::disableScissor;
    }

    @Override
    public Scope push() {
        graphics.pose()
            .pushPose();
        return () -> graphics.pose()
            .popPose();
    }

    @Override
    public void translate(int x, int y, int z) {
        graphics.pose()
            .translate(x, y, z);
    }

    private static Font font() {
        return Minecraft.getInstance().font;
    }
}
