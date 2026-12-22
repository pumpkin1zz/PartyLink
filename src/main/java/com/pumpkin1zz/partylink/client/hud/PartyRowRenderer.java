package com.pumpkin1zz.partylink.client.hud;

import com.mojang.blaze3d.systems.RenderSystem;
import com.pumpkin1zz.partylink.client.state.ClientPartyCache.Row;
import com.pumpkin1zz.partylink.config.ClientConfig.EffectMode;
import com.pumpkin1zz.partylink.core.model.PartyMemberRecord;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.*;

/**
 * 一行只读取一次遥测。头像、摘要和生命槽共享图标语义，药水和计时跟随名字排列。
 */
public record PartyRowRenderer(
        PartyMemberRecord member, boolean leader, boolean self, PlayerSkin skin, Row row) {
    public static final ResourceLocation CROWN =
            ResourceLocation.fromNamespaceAndPath("rps", "crown");
    private static final ResourceLocation STATUS_DEAD =
            ResourceLocation.fromNamespaceAndPath("rps", "status_dead");
    private static final int GOLD = 0xffffd674, RED = 0xffe05a64, WHITE = 0xfff8f6ee;

    private static Minecraft mc() {
        return Minecraft.getInstance();
    }

    private boolean alive() {
        return row != null && row.data().alive();
    }

    private boolean dead() {
        return row != null && !row.data().alive();
    }

    private boolean low() {
        return row != null
                && VitalAlert.isCritical(row.data().alive(), row.data().hp(), row.data().max());
    }

    private boolean has(String effect) {
        return row.data().effects().stream()
                .anyMatch(e -> e.id().equals(ResourceLocation.withDefaultNamespace(effect)));
    }

    private String heart() {
        return has("wither") ? "withered_" : has("poison") ? "poisoned_" : "";
    }

    private String food() {
        return has("hunger") ? "_hunger" : "";
    }

    private static String num(float n) {
        return n == (int) n ? Integer.toString((int) n) : String.format(Locale.ROOT, "%.1f", n);
    }

    private static int width(String value) {
        return mc().font.width(value);
    }

    private static void icon(GuiGraphics g, String path, int x, int y) {
        g.blitSprite(ResourceLocation.withDefaultNamespace("hud/" + path), x, y, 9, 9);
    }

    private String hint() {
        if (!alive()) {
            return Component.translatable(row == null ? "rps.offline" : "rps.dead").getString();
        }
        var player = mc().player;
        var t = row.data();
        if (!player.level().dimension().location().equals(t.dimension())) {
            String key = "dimension." + t.dimension().toLanguageKey();
            return I18n.exists(key) ? I18n.get(key) : I18n.get("rps.other");
        }
        return "";
    }

    public void portrait(GuiGraphics g, int x, int y, int size) {
        portrait(g, x, y, size, Util.getMillis());
    }

    private void portrait(GuiGraphics g, int x, int y, int size, long now) {
        PlayerFaceRenderer.draw(g, skin, x, y, size);
        if (row == null) {
            g.fill(x, y, x + size, y + size, 0x80000000);
        } else if (dead()) {
            g.fill(x, y, x + size, y + size, 0xa81c080c);
            int inset = (size - 8) / 2;
            g.blitSprite(STATUS_DEAD, x + inset, y + inset, 8, 8);
        } else if (low()) {
            g.fill(x, y, x + size, y + size, VitalAlert.criticalAvatarTint(now));
        }
    }

    private int portraitWidth(boolean avatar) {
        return avatar || dead() ? 10 : 0;
    }

    private boolean hasBadge() {
        return row != null && row.data().badge().isPresent();
    }

    private int nameX(boolean avatar) {
        return portraitWidth(avatar) + (hasBadge() ? 10 : 0) + (leader ? 11 : 0);
    }

    /**
     * 首行与下方各排共用左缘，徽章和皇冠只占用名字前的行内空间。
     */
    private void identity(GuiGraphics g, int y, boolean avatar, long now) {
        if (avatar) {
            portrait(g, 0, y, 8, now);
        } else if (dead()) {
            g.blitSprite(STATUS_DEAD, 0, y, 8, 8);
        }
        if (hasBadge()) {
            g.blitSprite(row.data().badge().get(), portraitWidth(avatar), y, 8, 8);
        }
        if (leader) {
            g.blitSprite(CROWN, nameX(avatar) - 11, y, 9, 7);
        }
    }

    private record Stat(String path, String value, int color) {}

    private List<Stat> stats() {
        var list = new ArrayList<Stat>();
        var t = row.data();
        list.add(
                new Stat(
                        "heart/" + heart() + "full",
                        num(t.hp()) + "/" + num(t.max()),
                        low() ? RED : WHITE));
        if (t.shield() > 0) {
            list.add(new Stat("heart/absorbing_full", "+" + num(t.shield()), GOLD));
        }
        list.add(new Stat("food_full" + food(), t.food() + "/20", WHITE));
        if (t.armor() > 0) {
            list.add(new Stat("armor_full", Integer.toString(t.armor()), WHITE));
        }
        return list;
    }

    public void summary(GuiGraphics g, int x, int y, int available) {
        if (dead()) {
            g.drawString(mc().font, Component.translatable("rps.dead"), x, y, 0xffff7878);
            return;
        }
        if (row == null) {
            g.drawString(mc().font, Component.translatable("rps.offline"), x, y, 0xffadb3c1);
            return;
        }
        var stats = stats();
        float scale = Math.min(1f, (float) available / statWidth(stats));
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        drawStats(g, stats, 0, 0);
        g.pose().popPose();
    }

    private static int statWidth(List<Stat> stats) {
        return stats.stream().mapToInt(s -> 18 + width(s.value())).sum();
    }

    private void drawStats(GuiGraphics g, List<Stat> stats, int x, int y) {
        for (var s : stats) {
            if (s.path().startsWith("heart/")) {
                icon(g, "heart/container", x, y);
            }
            if (s.path().startsWith("food_")) {
                icon(g, "food_empty" + food(), x, y);
            }
            icon(g, s.path(), x, y);
            g.drawString(mc().font, s.value(), x + 11, y + 1, s.color());
            x += 18 + width(s.value());
        }
    }

    private int hearts() {
        return row == null ? 10 : Math.min(10, (int) Math.ceil(row.data().max() / 2));
    }

    private static final float SCALE = .68f, NAME = .82f, TIME = .62f, MULT = .72f;
    private static final int STRIP = 81, STEP = 7, FIRST_ROW = 9;

    private record EffectIcon(TextureAtlasSprite sprite, String label, float alpha) {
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
            HeartStack health,
            HeartStack shield,
            boolean hunger,
            boolean armor) {}

    private static int scaled(String text, float scale) {
        return (int) Math.ceil(width(text) * scale);
    }

    private static void text(GuiGraphics g, String value, int x, int y, float scale, int color) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(mc().font, value, 0, 0, color);
        g.pose().popPose();
    }

    /**
     * 沿用原版 Gui.renderEffects 的最后十秒呼吸曲线。无限时长始终不闪烁。
     */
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
                row.data().effects().stream()
                        .filter(e -> BuiltInRegistries.MOB_EFFECT.containsKey(e.id()));
        return EffectStrip.select(registered, mc().level.getGameTime() - row.receivedTick(), mode);
    }

    /**
     * 顶行和数值排各自测宽。每排十个 9 像素图标共用边框，按 81 像素缩放，头像与数值排左缘对齐。
     */
    public Layout measure(boolean hunger, boolean armor, boolean avatar, EffectMode mode) {
        hunger &= alive();
        armor = armor && alive() && row.data().armor() > 0;
        var health = HeartStack.of(alive() ? row.data().hp() : 0);
        var shield = HeartStack.of(alive() ? row.data().shield() : 0);
        var strip = effects(mode);
        var icons =
                strip.entries().stream()
                        .map(
                                entry -> {
                                    var holder =
                                            BuiltInRegistries.MOB_EFFECT
                                                    .getHolder(entry.effect().id())
                                                    .orElseThrow();
                                    return new EffectIcon(
                                            mc().getMobEffectTextures().get(holder),
                                            strip.timed() ? entry.duration() : "",
                                            opacity(entry.ticks()));
                                })
                        .toList();
        String title = member.lastKnownName();
        String status = hint();
        int header =
                nameX(avatar)
                        + scaled(title, NAME)
                        + (status.isEmpty() ? 0 : 4 + scaled(status, NAME))
                        + (strip.overflow() ? scaled("...", NAME) : 0)
                        + 3
                        + icons.stream().mapToInt(EffectIcon::span).sum();
        int meter = (int) Math.ceil(STRIP * SCALE);
        int label = Math.max(scaled(health.multiplier(), MULT), scaled(shield.multiplier(), MULT));
        if (label > 0) {
            meter += 3 + label;
        }
        int count = 1 + (shield.layer() > 0 ? 1 : 0) + (hunger ? 1 : 0) + (armor ? 1 : 0);
        int bars = alive() ? row.data().bars().size() : 0;
        int height = FIRST_ROW + count * STEP + bars * 4 + 4;
        return new Layout(
                this,
                Math.max(header, meter) + 2,
                height,
                title,
                status,
                avatar,
                strip.overflow(),
                icons,
                health,
                shield,
                hunger,
                armor);
    }

    public void draw(GuiGraphics g, int y, Layout line) {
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
            g.blit(x, y, 0, 8, 8, e.sprite(), 1f, 1f, 1f, e.alpha());
            if (!e.label().isEmpty()) {
                text(g, e.label(), x + 9, y + 2, TIME, WHITE);
            }
            x += e.span();
        }
        if (line.overflow()) {
            text(g, "...", x, y - 1, NAME, WHITE);
        }
        int top = y + FIRST_ROW;
        drawHearts(g, top, line.health(), false, now);
        if (!alive()) {
            return;
        }
        top += STEP;
        if (line.shield().layer() > 0) {
            drawHearts(g, top, line.shield(), true, now);
            top += STEP;
        }
        if (line.hunger()) {
            secondary(g, top, "food_", food(), row.data().food());
            top += STEP;
        }
        if (line.armor()) {
            secondary(g, top, "armor_", "", row.data().armor());
            top += STEP;
        }
        for (var bar : row.data().bars()) {
            g.pose().pushPose();
            g.pose().translate(0, top, 0);
            g.pose().scale(SCALE, .5f, 1);
            g.fill(0, 0, STRIP, 5, 0xdd0b1017);
            g.fill(
                    0,
                    0,
                    Math.round(STRIP * Math.min(1, bar.current() / bar.max())),
                    5,
                    0xff000000 | bar.color());
            g.pose().popPose();
            top += 4;
        }
    }

    private static void beginStrip(GuiGraphics g, int top) {
        g.pose().pushPose();
        g.pose().translate(0, top, 0);
        g.pose().scale(SCALE, SCALE, 1);
    }

    /**
     * 只绘制与顶层相邻的满心底层，半心透明处自然露出底色。金心共用一排和倍率，但不变色。
     */
    private void drawHearts(GuiGraphics g, int top, HeartStack stack, boolean shield, long now) {
        boolean damageFlash =
                !shield
                        && alive()
                        && now - row.damagedAt() < 400
                        && (now - row.damagedAt()) / 100 % 2 == 0;
        // 危急节拍只改变空槽边框，真实受伤才切换心形填充，保留叠心层色。
        boolean containerBlink =
                damageFlash || (!shield && low() && VitalAlert.criticalContainerBlink(now));
        String special = shield ? "absorbing_" : alive() ? heart() : "";
        int slots = shield ? Math.min(10, (int) Math.ceil(row.data().shield() / 2)) : hearts();
        beginStrip(g, top);
        if (!alive()) {
            RenderSystem.enableBlend();
            g.setColor(1, 1, 1, .42f);
        }
        for (int i = 0; i < slots; i++) {
            int x = i * 8;
            int dy = !shield && low() && Math.floorMod(now / 90 + i * 7, 4) == 0 ? 1 : 0;
            icon(g, containerBlink ? "heart/container_blinking" : "heart/container", x, dy);
            if (stack.layer() > 1) {
                heartIcon(g, stack.below(), shield ? "absorbing_" : "", false, damageFlash, x, dy);
            }
            int remaining = stack.points() - i * 2;
            if (remaining > 0) {
                heartIcon(g, stack.top(), special, remaining == 1, damageFlash, x, dy);
            }
        }
        if (!alive()) {
            g.setColor(1, 1, 1, 1);
            RenderSystem.disableBlend();
        }
        g.pose().popPose();
        if (stack.layer() > 1) {
            text(
                    g,
                    stack.multiplier(),
                    (int) Math.ceil(STRIP * SCALE) + 3,
                    top,
                    MULT,
                    shield ? GOLD : stack.top().label);
        }
    }

    private static void heartIcon(
            GuiGraphics g,
            HeartStack.Palette palette,
            String special,
            boolean half,
            boolean flash,
            int x,
            int y) {
        String part = half ? "half" : "full";
        if (!special.isEmpty() || palette == HeartStack.Palette.RED || flash) {
            icon(g, "heart/" + special + part + (flash ? "_blinking" : ""), x, y);
        } else {
            var sprite =
                    ResourceLocation.fromNamespaceAndPath(
                            "rps", "heart_" + palette.name().toLowerCase(Locale.ROOT) + "_" + part);
            g.blitSprite(sprite, x, y, 9, 9);
        }
    }

    private void secondary(GuiGraphics g, int top, String prefix, String suffix, int value) {
        beginStrip(g, top);
        for (int i = 0; i < 10; i++) {
            int remaining = value - i * 2;
            if (remaining > 0 && prefix.equals("food_")) {
                icon(g, "food_empty" + suffix, i * 8, 0);
            }
            icon(
                    g,
                    prefix + (remaining >= 2 ? "full" : remaining == 1 ? "half" : "empty") + suffix,
                    i * 8,
                    0);
        }
        g.pose().popPose();
    }
}
