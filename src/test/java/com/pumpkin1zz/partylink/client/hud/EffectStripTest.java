package com.pumpkin1zz.partylink.client.hud;

import static org.junit.jupiter.api.Assertions.*;

import com.pumpkin1zz.partylink.config.ClientConfig.EffectMode;
import com.pumpkin1zz.partylink.network.dto.TelemetryDto.Effect;

import net.minecraft.resources.ResourceLocation;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;

class EffectStripTest {
    private static Effect effect(int ticks, boolean harmful) {
        return new Effect(
                ResourceLocation.withDefaultNamespace(harmful ? "weakness" : "speed"),
                0,
                ticks,
                harmful);
    }

    @Test
    void priorityAfterExpiryAndFiltering() {
        var effects =
                List.of(
                        effect(-1, false),
                        effect(21, false),
                        effect(-1, true),
                        effect(41, true),
                        effect(20, true),
                        effect(30, true));
        var all = EffectStrip.select(effects.stream(), 20, EffectMode.ALL);
        assertEquals(
                List.of(10L, 21L, -1L, 1L, -1L),
                all.entries().stream().map(EffectStrip.Entry::ticks).toList());
        var harmful = EffectStrip.select(effects.stream(), 20, EffectMode.HARMFUL_ONLY);
        assertEquals(all.entries().subList(0, 3), harmful.entries());
        assertTrue(harmful.timed());
        assertTrue(EffectStrip.select(effects.stream(), 20, EffectMode.OFF).entries().isEmpty());
        assertEquals(
                List.of("1", "2", ""),
                harmful.entries().stream().map(EffectStrip.Entry::duration).toList());
    }

    @Test
    void tierBoundaries() {
        for (int n = 1; n <= 8; n++) {
            int count = n;
            var strip =
                    EffectStrip.select(
                            IntStream.rangeClosed(1, n)
                                    .mapToObj(i -> effect((count + 1 - i) * 20, false)),
                            0,
                            EffectMode.ALL);
            assertEquals(n <= 3, strip.timed());
            assertEquals(n > 6, strip.overflow());
            assertEquals(Math.min(6, n), strip.entries().size());
            assertEquals(Math.min(6, n) * 20, strip.entries().getLast().ticks());
        }
    }
}
