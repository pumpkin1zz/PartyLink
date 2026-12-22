package com.pumpkin1zz.partylink.client.hud;

import com.pumpkin1zz.partylink.config.ClientConfig.EffectMode;
import com.pumpkin1zz.partylink.network.dto.TelemetryDto.Effect;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * 先剔除已结束和隐藏的状态，再决定图标密度。只需保留第七项来判断是否省略。
 * 无限时长不参与倒计时，在同类状态中排在所有有限时长之后。
 */
record EffectStrip(List<Entry> entries, boolean overflow) {
    private static final int LIMIT = 6;

    record Entry(Effect effect, long ticks) {
        String duration() {
            if (ticks < 0) {
                return "";
            }
            long seconds = (ticks + 19) / 20;
            return seconds >= 3600
                    ? seconds / 3600 + "h"
                    : seconds >= 60 ? seconds / 60 + "m" : Long.toString(seconds);
        }
    }

    boolean timed() {
        return entries.size() <= 3;
    }

    static EffectStrip select(Stream<Effect> effects, long elapsed, EffectMode mode) {
        if (mode == EffectMode.OFF) {
            return new EffectStrip(List.of(), false);
        }
        var ordered =
                effects.filter(e -> mode == EffectMode.ALL || e.harmful())
                        .filter(e -> e.ticks() < 0 || e.ticks() > elapsed)
                        .map(e -> new Entry(e, e.ticks() < 0 ? -1 : e.ticks() - elapsed))
                        .sorted(
                                Comparator.comparing((Entry e) -> !e.effect().harmful())
                                        .thenComparingLong(
                                                e -> e.ticks() < 0 ? Long.MAX_VALUE : e.ticks()))
                        .limit(LIMIT + 1)
                        .toList();
        return ordered.size() > LIMIT
                ? new EffectStrip(ordered.subList(0, LIMIT), true)
                : new EffectStrip(ordered, false);
    }
}
