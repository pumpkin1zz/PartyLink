package com.pumpkin1zz.partylink.server.telemetry;

import com.pumpkin1zz.partylink.api.view.MemberTelemetryView;
import com.pumpkin1zz.partylink.network.dto.TelemetryDto.*;
import com.pumpkin1zz.partylink.network.dto.TelemetryDto;

import java.util.List;

/**
 * 与上次实际推送值比较，微小变化会累积。效果按经过的游戏刻预测，正常倒计时不发包。
 */
public record MemberTelemetrySnapshot(TelemetryDto data, int tick) {
    public MemberTelemetryView view() {
        return new MemberTelemetryView(
                data.id(),
                data.hp(),
                data.max(),
                data.shield(),
                data.alive(),
                data.food(),
                data.armor(),
                data.dimension(),
                data.x(),
                data.y(),
                data.z());
    }

    private static boolean changed(float a, float b) {
        return Math.abs(a - b) >= 0.05f || (a == 0) != (b == 0);
    }

    public boolean dirty(MemberTelemetrySnapshot previous) {
        var old = previous.data;
        if (changed(data.hp(), old.hp())
                || changed(data.max(), old.max())
                || changed(data.shield(), old.shield())
                || (data.hp() >= data.max()) != (old.hp() >= old.max())
                || data.food() != old.food()
                || data.armor() != old.armor()
                || data.alive() != old.alive()
                || !data.dimension().equals(old.dimension())
                || !data.badge().equals(old.badge())
                || !data.portrait().equals(old.portrait())
                || data.subUnits().size() != old.subUnits().size()) return true;
        int elapsed = tick - previous.tick;
        for (int i = 0; i < data.subUnits().size(); i++) {
            var a = data.subUnits().get(i);
            var b = old.subUnits().get(i);
            if (!a.id().equals(b.id()) || !a.name().equals(b.name()) || a.alive() != b.alive()
                    || !a.dimension().equals(b.dimension()) || !a.entityAvatar().equals(b.entityAvatar())
                    || !a.portrait().equals(b.portrait()) || !a.badge().equals(b.badge())
                    || contentChanged(a.bars(), b.bars(), a.effects(), b.effects(), elapsed)) return true;
        }
        double x = data.x() - old.x(), y = data.y() - old.y(), z = data.z() - old.z();
        if (x * x + y * y + z * z > 4) {
            return true;
        }
        return contentChanged(data.bars(), old.bars(), data.effects(), old.effects(), elapsed);
    }

    private static boolean contentChanged(List<Bar> bars, List<Bar> oldBars,
            List<Effect> effects, List<Effect> oldEffects, int elapsed) {
        if (bars.size() != oldBars.size() || effects.size() != oldEffects.size()) return true;
        for (int i = 0; i < bars.size(); i++) {
            var a = bars.get(i);
            var b = oldBars.get(i);
            if (!a.id().equals(b.id())
                    || a.color() != b.color() || a.slot() != b.slot()
                    || changed(a.current(), b.current())
                    || changed(a.max(), b.max())
                    || (a.current() >= a.max()) != (b.current() >= b.max())) {
                return true;
            }
        }
        for (int i = 0; i < effects.size(); i++) {
            var a = effects.get(i);
            var b = oldEffects.get(i);
            if (!a.id().equals(b.id())
                    || a.amplifier() != b.amplifier()
                    || a.harmful() != b.harmful()
                    || (a.ticks() < 0) != (b.ticks() < 0)
                    || a.ticks() >= 0
                            && Math.abs((long) a.ticks() - b.ticks() + elapsed) > 2) {
                return true;
            }
        }
        return false;
    }
}
