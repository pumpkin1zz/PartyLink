package com.pumpkin1zz.partylink.feature.marker;

import static org.junit.jupiter.api.Assertions.*;

import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;

class ScreenProjectionTest {
    private ScreenProjection point(double x, double y, double z) {
        return ScreenProjection.project(
                x,
                y,
                z,
                new Matrix4f(),
                new Matrix4f().perspective((float) Math.PI / 2, 2, .1f, 100),
                400,
                200,
                26);
    }

    @Test
    void front() {
        var p = point(1, 1, -2);
        assertTrue(p.onScreen());
        assertEquals(250, p.x(), .001);
        assertEquals(50, p.y(), .001);
    }

    @Test
    void side() {
        var p = point(10, 1, -1);
        assertFalse(p.onScreen());
        assertEquals(374, p.x(), .001);
        assertEquals(82.6, p.y(), .001);
    }

    @Test
    void behind() {
        var p = point(0, 0, 1);
        assertFalse(p.onScreen());
        assertEquals(200, p.x());
        assertEquals(174, p.y());
        assertEquals(Math.PI / 2, p.angle(), .001);
        assertEquals(374, point(1, 0, 1).x());
        assertEquals(26, point(-1, 0, 1).x());
    }
}
