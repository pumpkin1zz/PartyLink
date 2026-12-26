package com.pumpkin1zz.partylink.client.hud;

import net.minecraft.client.renderer.RenderPipelines;
import com.pumpkin1zz.partylink.api.client.*;
import com.pumpkin1zz.partylink.client.hud.bar.*;
import com.pumpkin1zz.partylink.client.state.ClientPartyCache.Row;
import com.pumpkin1zz.partylink.config.ClientConfig.EffectMode;
import com.pumpkin1zz.partylink.core.model.PartyMemberRecord;
import com.pumpkin1zz.partylink.network.dto.TelemetryDto.*;

import net.minecraft.util.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.Gui;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

import java.util.*;

/**
 * 一行只读取一次遥测。头像、摘要和生命槽共享图标语义，药水和计时跟随名字排列。
 */
public record PartyRowRenderer(
        PartyMemberRecord member, boolean leader, boolean self, PlayerSkin skin, Row row,
        SubUnit unit, EntityPortraitRenderer portraits) {

    public PartyRowRenderer(PartyMemberRecord member, boolean leader, boolean self, PlayerSkin skin, Row row) {
        this(member, leader, self, skin, row, null, null);
    }

    public int indent() {
        return unit == null ? 0 : 6;
    }

    private String name() {
        return unit == null ? member.lastKnownName() : unit.name();
    }
    private Identifier dimension() {
        return unit == null ? row.data().dimension() : unit.dimension();
    }

    private HudBarStyle style() {
        if (row == null) return new HudBarStyle(false, false, -400, List.of());
        return new HudBarStyle(alive(), low(), unit == null ? row.damagedAt() : row.damagedAt(unit.id()),
                unit == null ? row.data().effects() : unit.effects());
    }

    public static final Identifier CROWN =
            Identifier.fromNamespaceAndPath("rps", "crown");
    private static final Identifier STATUS_DEAD =
            Identifier.fromNamespaceAndPath("rps", "status_dead");
    private static final int GOLD = 0xffffd674, RED = 0xffe05a64, WHITE = 0xfff8f6ee;

    private static Minecraft mc() {
        return Minecraft.getInstance();
    }

    private boolean alive() {
        return row != null && (unit == null ? row.data().alive() : unit.alive());
    }

    private boolean dead() {
        return row != null && !alive();
    }

    private boolean low() {
        if (unit != null) return unit.health().map(b -> VitalAlert.isCritical(alive(), b.current(), b.max())).orElse(false);
        return row != null
                && VitalAlert.isCritical(row.data().alive(), row.data().hp(), row.data().max());
    }

    private static String num(float n) {
        return n == (int) n ? Integer.toString((int) n) : String.format(Locale.ROOT, "%.1f", n);
    }

    private static int width(String value) {
        return mc().font.width(value);
    }

    private static void icon(GuiGraphicsExtractor g, String path, int x, int y) {
        g.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace("hud/" + path), x, y, 9, 9);
    }

    private String hint() {
        if (!alive()) {
            return Component.translatable(row == null ? "rps.offline" : "rps.dead").getString();
        }
        var player = mc().player;
        if (!player.level().dimension().identifier().equals(dimension())) {
            String key = "dimension." + dimension().toLanguageKey();
            return I18n.exists(key) ? I18n.get(key) : I18n.get("rps.other");
        }
        return "";
    }

    public void portrait(GuiGraphicsExtractor g, int x, int y, int size) {
        portrait(g, x, y, size, Util.getMillis());
    }

    private void portrait(GuiGraphicsExtractor g, int x, int y, int size, long now) {
        var portrait = unit != null ? unit.portrait() : row == null ? Optional.<Identifier>empty() : row.data().portrait();
        if (portrait.isPresent()) {
            var id = portrait.get();
            var context = new PortraitContext(unit == null ? member.playerId() : unit.id(), name(), unit == null, alive(), dimension());
            PartyClientApi.portraitRenderer(id).ifPresentOrElse(
                    renderer -> renderer.render(g, context, x, y, size),
                    () -> g.blitSprite(RenderPipelines.GUI_TEXTURED, id, x, y, size, size));
        } else if (unit == null) {
            PlayerFaceExtractor.extractRenderState(g, skin, x, y, size);
        } else {
            unit.entityAvatar().ifPresent(a -> portraits.draw(g, a, x, y, size));
        }
        g.nextStratum();
        if (row == null) {
            g.fill(x, y, x + size, y + size, 0x80000000);
        } else if (dead()) {
            g.fill(x, y, x + size, y + size, 0xa81c080c);
            int inset = (size - 8) / 2;
            g.blitSprite(RenderPipelines.GUI_TEXTURED, STATUS_DEAD, x + inset, y + inset, 8, 8);
        } else if (low()) {
            g.fill(x, y, x + size, y + size, VitalAlert.criticalAvatarTint(now));
        }
    }

    private boolean showPortrait(boolean avatar) {
        return avatar && (unit == null || unit.portrait().isPresent() || unit.entityAvatar().isPresent());
    }

    private int portraitWidth(boolean avatar) {
        return showPortrait(avatar) || dead() ? 10 : 0;
    }

    private Optional<Identifier> badge() {
        return unit != null ? unit.badge() : row == null ? Optional.empty() : row.data().badge();
    }

    private int nameX(boolean avatar) {
        return portraitWidth(avatar) + (badge().isPresent() ? 10 : 0) + (leader ? 11 : 0);
    }

    private void identity(GuiGraphicsExtractor g, int y, boolean avatar, long now) {
        if (showPortrait(avatar)) {
            portrait(g, 0, y, 8, now);
        } else if (dead()) {
            g.blitSprite(RenderPipelines.GUI_TEXTURED, STATUS_DEAD, 0, y, 8, 8);
        }
        if (badge().isPresent()) {
            g.blitSprite(RenderPipelines.GUI_TEXTURED, badge().get(), portraitWidth(avatar), y, 8, 8);
        }
        if (leader) {
            g.blitSprite(RenderPipelines.GUI_TEXTURED, CROWN, nameX(avatar) - 11, y, 9, 7);
        }
    }

    private record Stat(String path, String value, int color) {}

    private List<Stat> stats() {
        var list = new ArrayList<Stat>();
        var t = row.data();
        list.add(
                new Stat(
                        "heart/" + style().heart() + "full",
                        num(t.hp()) + "/" + num(t.max()),
                        low() ? RED : WHITE));
        if (t.shield() > 0) {
            list.add(new Stat("heart/absorbing_full", "+" + num(t.shield()), GOLD));
        }
        list.add(new Stat("food_full" + style().food(), t.food() + "/20", WHITE));
        if (t.armor() > 0) {
            list.add(new Stat("armor_full", Integer.toString(t.armor()), WHITE));
        }
        return list;
    }

    public void summary(GuiGraphicsExtractor g, int x, int y, int available) {
        if (dead()) {
            g.text(mc().font, Component.translatable("rps.dead"), x, y, 0xffff7878);
            return;
        }
        if (row == null) {
            g.text(mc().font, Component.translatable("rps.offline"), x, y, 0xffadb3c1);
            return;
        }
        var stats = stats();
        float scale = Math.min(1f, (float) available / statWidth(stats));
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        drawStats(g, stats, 0, 0);
        g.pose().popMatrix();
    }

    private static int statWidth(List<Stat> stats) {
        return stats.stream().mapToInt(s -> 18 + width(s.value())).sum();
    }

    private void drawStats(GuiGraphicsExtractor g, List<Stat> stats, int x, int y) {
        for (var s : stats) {
            if (s.path().startsWith("heart/")) {
                icon(g, "heart/container", x, y);
            }
            if (s.path().startsWith("food_")) {
                icon(g, "food_empty" + style().food(), x, y);
            }
            icon(g, s.path(), x, y);
            g.text(mc().font, s.value(), x + 11, y + 1, s.color());
            x += 18 + width(s.value());
        }
    }

    private static final float NAME = .82f, TIME = .62f;
    private static final int FIRST_ROW = 9;

    public record MeasuredBar(HudBarEntry entry, BarSize size) {}

    private record EffectIcon(Identifier sprite, String label, float alpha) {
        int span() {
            return label.isEmpty() ? 9 : 11 + scaled(label, TIME);
        }
    }

    public record Layout(
            PartyRowRenderer renderer,
            int width,
            int height,
            String title,
            String status,
            boolean avatar,
            boolean overflow,
            List<EffectIcon> effects,
            List<MeasuredBar> bars) {}

    private static int scaled(String text, float scale) {
        return (int) Math.ceil(width(text) * scale);
    }

    private static void text(GuiGraphicsExtractor g, String value, int x, int y, float scale, int color) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.text(mc().font, value, 0, 0, color);
        g.pose().popMatrix();
    }

    private static float opacity(long ticks) {
        if (ticks < 0 || ticks > 200) {
            return 1;
        }
        int seconds = 10 - (int) ticks / 20;
        return Mth.clamp(ticks / 10f / 5f * .5f, 0f, .5f)
                + Mth.cos(ticks * (float) Math.PI / 5f) * Mth.clamp(seconds / 10f * .25f, 0f, .25f);
    }

    private EffectStrip effects(EffectMode mode) {
        if (!alive()) {
            return new EffectStrip(List.of(), false);
        }
        var registered =
                style().effects().stream()
                        .filter(e -> BuiltInRegistries.MOB_EFFECT.containsKey(e.id()));
        return EffectStrip.select(registered, mc().level.getGameTime() - row.receivedTick(), mode);
    }

    public Layout measure(boolean hunger, boolean armor, boolean avatar, EffectMode mode) {
        var assembler = new HudBarAssembler(style());
        var entries = unit != null ? assembler.unit(unit) : assembler.player(row == null ? null : row.data(), hunger, armor);
        var bars = entries.stream().map(entry -> new MeasuredBar(entry, entry.measure())).toList();
        var strip = effects(mode);
        var icons =
                strip.entries().stream()
                        .map(
                                entry -> {
                                    var holder =
                                            BuiltInRegistries.MOB_EFFECT
                                                    .get(entry.effect().id())
                                                    .orElseThrow();
                                    return new EffectIcon(
                                            Gui.getMobEffectSprite(holder),
                                            strip.timed() ? entry.duration() : "",
                                            opacity(entry.ticks()));
                                })
                        .toList();
        String title = name();
        String status = hint();
        int header =
                nameX(avatar)
                        + scaled(title, NAME)
                        + (status.isEmpty() ? 0 : 4 + scaled(status, NAME))
                        + (strip.overflow() ? scaled("...", NAME) : 0)
                        + 3
                        + icons.stream().mapToInt(EffectIcon::span).sum();
        int meter = bars.stream().mapToInt(b -> b.size().width()).max().orElse(0);
        int height = FIRST_ROW + bars.stream().mapToInt(b -> b.size().height()).sum() + 4;
        return new Layout(this, indent() + Math.max(header, meter) + 2, height, title, status,
                avatar, strip.overflow(), icons, bars);
    }

    public void draw(GuiGraphicsExtractor g, int y, Layout line) {
        long now = Util.getMillis();
        identity(g, y, line.avatar(), now);
        int color =
                row == null
                        ? 0xffc9cdd8
                        : dead() ? 0xffd6a4a4 : low() ? VitalAlert.criticalNameColor(now) : WHITE;
        int x = nameX(line.avatar());
        text(g, line.title(), x, y + 1, NAME, color);
        x += scaled(line.title(), NAME);
        if (!line.status().isEmpty()) {
            x += 4;
            text(
                    g,
                    line.status(),
                    x,
                    y + 1,
                    NAME,
                    dead() ? VitalAlert.deadStatusColor(now) : color);
            x += scaled(line.status(), NAME);
        }
        x += 3;
        for (var e : line.effects()) {
            g.blitSprite(RenderPipelines.GUI_TEXTURED, e.sprite(), x, y, 8, 8, e.alpha());
            if (!e.label().isEmpty()) {
                text(g, e.label(), x + 9, y + 2, TIME, WHITE);
            }
            x += e.span();
        }
        if (line.overflow()) {
            text(g, "...", x, y - 1, NAME, WHITE);
        }
        int top = y + FIRST_ROW;
        for (var bar : line.bars()) {
            bar.entry().render(g, top, now);
            top += bar.size().height();
        }
    }
}
