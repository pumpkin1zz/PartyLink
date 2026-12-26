package com.pumpkin1zz.partylink.client.hud.bar;

import static com.pumpkin1zz.partylink.client.hud.bar.HeartStack.Palette.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class HeartStackTest {
    @Test
    void boundsAndHalfHearts() {
        assertEquals(new HeartStack(0, 0), HeartStack.of(0));
        assertEquals(new HeartStack(1, 1), HeartStack.of(.1f));
        assertEquals("", HeartStack.of(20).multiplier());
        assertEquals(new HeartStack(2, 1), HeartStack.of(20.01f));
        assertEquals(new HeartStack(2, 6), HeartStack.of(26));
        assertEquals(new HeartStack(2, 20), HeartStack.of(40));
        assertEquals(new HeartStack(5, 4), HeartStack.of(84));
        assertEquals("×5", HeartStack.of(84).multiplier());
        assertEquals("×25", HeartStack.of(500).multiplier());
    }

    @Test
    void colorCyclesIndependentlyOfLayerCount() {
        var colors = new HeartStack.Palette[] {RED, ORANGE, BLUE, PURPLE};
        for (int i = 0; i < 25; i++) {
            var stack = HeartStack.of(i * 20 + 1);
            assertEquals(colors[i % 4], stack.top());
            if (i > 0) {
                assertEquals(HeartStack.of(i * 20).top(), stack.below());
                assertNotEquals(stack.top(), stack.below());
            }
        }
    }
}
