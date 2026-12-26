package com.pumpkin1zz.partylink.client.hud;

import static org.junit.jupiter.api.Assertions.*;

import com.pumpkin1zz.partylink.client.hud.bar.VitalAlert;

import org.junit.jupiter.api.Test;

class VitalAlertTest {
    @Test
    void criticalThreshold() {
        assertTrue(VitalAlert.isCritical(true, 0, 100));
        assertTrue(VitalAlert.isCritical(true, 25, 100));
        assertFalse(VitalAlert.isCritical(true, 25.1f, 100));
        assertFalse(VitalAlert.isCritical(true, 0, 0));
        assertFalse(VitalAlert.isCritical(false, 0, 20));
    }

    @Test
    void criticalCycle() {
        assertEquals(0f, VitalAlert.criticalPulse(0));
        assertEquals(1f, VitalAlert.criticalPulse(425));
        assertEquals(0xffff5555, VitalAlert.criticalNameColor(0));
        assertEquals(0xffffd9d9, VitalAlert.criticalNameColor(425));
        assertEquals(0x18ff2a32, VitalAlert.criticalAvatarTint(0));
        assertEquals(0x54ff2a32, VitalAlert.criticalAvatarTint(425));
        for (int i = 0; i < 850; i++) {
            float pulse = VitalAlert.criticalPulse(i);
            assertTrue(pulse >= 0 && pulse <= 1);
            assertEquals(pulse, VitalAlert.criticalPulse(i + 850));
            int name = VitalAlert.criticalNameColor(i);
            assertEquals(name, VitalAlert.criticalNameColor(i + 850));
            assertTrue(name >= 0xffff5555 && name <= 0xffffd9d9);
            int tint = VitalAlert.criticalAvatarTint(i);
            assertTrue(tint >= 0x18ff2a32 && tint <= 0x54ff2a32);
            assertEquals(tint, VitalAlert.criticalAvatarTint(i + 850));
            assertEquals(i < 425, VitalAlert.criticalContainerBlink(i));
            assertEquals(i < 425, VitalAlert.criticalContainerBlink(i + 850));
        }
    }

    @Test
    void deadCycle() {
        assertEquals(0x98ff7878, VitalAlert.deadStatusColor(0));
        assertEquals(0xf8ff7878, VitalAlert.deadStatusColor(1000));
        for (int i = 0; i < 2000; i++) {
            int color = VitalAlert.deadStatusColor(i);
            assertEquals(color, VitalAlert.deadStatusColor(i + 2000));
            assertTrue(color >= 0x98ff7878 && color <= 0xf8ff7878);
            assertEquals(0xff7878, color & 0xffffff);
        }
    }
}
