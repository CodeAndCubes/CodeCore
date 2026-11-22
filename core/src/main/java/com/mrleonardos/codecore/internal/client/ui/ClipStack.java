package com.mrleonardos.codecore.internal.client.ui;

import java.util.ArrayDeque;
import java.util.Deque;

public final class ClipStack {

    private final Deque<int[]> rects = new ArrayDeque<>();
    private final Applier applier;

    public ClipStack(Applier applier) {
        this.applier = applier;
    }

    public int depth() {
        return rects.size();
    }

    public void open(int x, int y, int width, int height) {
        rects.push(new int[] { x, y, width, height });
        apply();
    }

    public void restore(int depth) {
        while (rects.size() > depth) {
            rects.pop();
        }
        apply();
    }

    private void apply() {
        int[] top = rects.peek();
        if (top == null) {
            applier.off();
        } else {
            applier.on(top[0], top[1], top[2], top[3]);
        }
    }

    public interface Applier {

        void on(int x, int y, int width, int height);

        void off();
    }
}
