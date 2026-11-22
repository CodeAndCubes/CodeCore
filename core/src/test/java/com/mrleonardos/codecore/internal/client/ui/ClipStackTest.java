package com.mrleonardos.codecore.internal.client.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ClipStackTest {

    private final List<String> applied = new ArrayList<>();
    private final ClipStack stack = new ClipStack(new ClipStack.Applier() {

        @Override
        public void on(int x, int y, int width, int height) {
            applied.add(x + "," + y + " " + width + "x" + height);
        }

        @Override
        public void off() {
            applied.add("off");
        }
    });

    @Test
    @DisplayName("закрытие вложенной обрезки возвращает внешнюю, а не снимает всё")
    void nestedClipRestoresTheOuterOne() {
        stack.open(0, 0, 100, 100);
        int outer = stack.depth();
        stack.open(10, 10, 20, 20);

        stack.restore(outer);
        stack.restore(0);

        assertEquals(Arrays.asList("0,0 100x100", "10,10 20x20", "0,0 100x100", "off"), applied);
    }

    @Test
    @DisplayName("исключение внутри области не оставляет обрезку висеть")
    void exceptionInsideTheScopeStillRestores() {
        int before = stack.depth();

        assertThrows(IllegalStateException.class, () -> {
            try {
                stack.open(1, 2, 3, 4);
                stack.open(5, 6, 7, 8);
                throw new IllegalStateException("отрисовка упала");
            } finally {
                stack.restore(before);
            }
        });

        assertEquals(0, stack.depth());
        assertEquals("off", applied.get(applied.size() - 1));
    }
}
