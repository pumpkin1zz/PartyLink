package com.pumpkin1zz.partylink.api;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.util.UUID;

class PartyColorsTest {
    @Test
    void deterministicAndOpaque() {
        var id = UUID.fromString("380df991-f603-344c-a090-369bad2a924a");
        int first = PartyColors.of(id);
        assertEquals(first, PartyColors.of(id));
        assertEquals(0xff000000, first & 0xff000000);
    }

    @Test
    void blackHashMapsToNeutralBrightGray() {
        assertEquals(0xffe6e6e6, PartyColors.of(new UUID(0L, 0L)));
        assertEquals(0xffe6e6e6, PartyColors.of(new UUID(0x01000000L, 0L)));
    }

    @Test
    void locksBrightnessAndPreservesHueSaturation() {
        var ids =
                new UUID[] {
                    UUID.fromString("380df991-f603-344c-a090-369bad2a924a"),
                    UUID.fromString("00000000-0000-4000-8000-00000020d0ff"),
                    UUID.fromString("12345678-9abc-4def-8123-456789abcdef"),
                    UUID.fromString("00000000-0000-4000-8000-000000010203"),
                    UUID.fromString("00000000-0000-4000-8000-000000ff00ff"),
                    UUID.randomUUID(),
                    UUID.randomUUID()
                };
        for (var id : ids) {
            int hash = id.hashCode();
            int sr = (hash >>> 16) & 0xff;
            int sg = (hash >>> 8) & 0xff;
            int sb = hash & 0xff;
            if (Math.max(sr, Math.max(sg, sb)) == 0) continue;

            int argb = PartyColors.of(id);
            int r = (argb >>> 16) & 0xff;
            int g = (argb >>> 8) & 0xff;
            int b = argb & 0xff;
            int max = Math.max(r, Math.max(g, b));
            assertTrue(Math.abs(max - 230) <= 1, "max=" + max + " for " + id);

            float[] src = Color.RGBtoHSB(sr, sg, sb, null);
            float[] dst = Color.RGBtoHSB(r, g, b, null);
            // 低原始亮度整数取整时会带来量化误差，此处只验证色相与饱和度基本保持不变。
            float rawMax = Math.max(sr, Math.max(sg, sb));
            float tol = Math.min(0.08f, 1.5f / rawMax + 0.01f);
            float hueDiff = Math.abs(src[0] - dst[0]);
            hueDiff = Math.min(hueDiff, 1f - hueDiff);
            if (src[1] > 0.05f) assertTrue(hueDiff <= tol, "hueDiff=" + hueDiff + " for " + id);
            assertTrue(Math.abs(src[1] - dst[1]) <= tol, "satDiff for " + id);
            assertEquals(0.9f, dst[2], 0.01f);
        }
    }

    @Test
    void samplePlayersHaveDistinctColors() {
        int dev = PartyColors.of(UUID.fromString("380df991-f603-344c-a090-369bad2a924a"));
        int partner = PartyColors.of(UUID.fromString("00000000-0000-4000-8000-00000020d0ff"));
        assertNotEquals(dev, partner);
        assertEquals(0xffe6860f, dev);
        assertEquals(0xff1d82e6, partner);
    }
}
