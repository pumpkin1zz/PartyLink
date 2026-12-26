package com.pumpkin1zz.partylink.client.hud;

import net.neoforged.neoforge.client.gui.GuiLayer;
import com.pumpkin1zz.partylink.client.screen.*;
import com.pumpkin1zz.partylink.client.state.ClientPartyCache;
import com.pumpkin1zz.partylink.config.ClientConfig;
import com.pumpkin1zz.partylink.core.model.*;
import com.pumpkin1zz.partylink.network.dto.TelemetryDto;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.resources.Identifier;

import java.util.*;

/**
 * 正式 HUD 与排版预览共用测量结果。管理页显式包含自己，队长角标不增加行高。
 */
public record PartyListHudLayer(ClientPartyCache cache) implements GuiLayer {
    public record Bounds(int x, int y, int width, int height, double scale) {
        public boolean contains(double px, double py) {
            return px >= x && px < x + width && py >= y && py < y + height;
        }
    }

    public List<PartyRowRenderer> rows(boolean showSelf, boolean first, boolean showOffline) {
        var result = new ArrayList<PartyRowRenderer>();
        var portraits = new EntityPortraitRenderer(cache);
        for (var player : playerRows(showSelf, first, showOffline)) {
            result.add(player);
            if (player.row() == null) continue;
            for (var unit : player.row().data().subUnits()) {
                result.add(new PartyRowRenderer(player.member(), false, false, null, player.row(), unit, portraits));
            }
        }
        return result;
    }

    public List<PartyRowRenderer> playerRows(boolean showSelf, boolean first, boolean showOffline) {
        if (cache.party().isEmpty()) {
            return List.of();
        }
        var p = cache.party().get();
        var me = Minecraft.getInstance().player.getUUID();
        var data = cache.rows();
        return PartyRowSorter.visible(p, me, data.keySet(), first, showSelf, showOffline).stream()
                .map(
                        m ->
                                new PartyRowRenderer(
                                        m,
                                        p.leaderId().equals(m.playerId()),
                                        me.equals(m.playerId()),
                                        cache.skin(m.playerId()),
                                        data.get(m.playerId())))
                .toList();
    }

    private static TelemetryDto.Effect effect(String id, int seconds, boolean harmful) {
        return new TelemetryDto.Effect(
                Identifier.withDefaultNamespace(id), 0, seconds * 20, harmful);
    }

    public List<PartyRowRenderer> examples(boolean showOffline) {
        var mc = Minecraft.getInstance();
        var player = mc.player;
        var names =
                List.of(
                        player.getGameProfile().name(),
                        "Mira",
                        "Cedar",
                        "Orion",
                        "Kael",
                        "Frost");
        int[] health = {20, 26, 84, 4, 0, 0};
        int[] maximum = {20, 40, 100, 20, 20, 20};
        int[] armor = {15, 0, 12, 6, 0, 0};
        var rows = new ArrayList<PartyRowRenderer>();
        for (int i = 0; i < names.size() - (showOffline ? 0 : 1); i++) {
            var id = i == 0 ? player.getUUID() : new UUID(0, i);
            var effects =
                    switch (i) {
                        case 0 ->
                                List.of(
                                        effect("regeneration", 44, false),
                                        effect("speed", 190, false));
                        case 3 -> List.of(effect("poison", 13, true), effect("hunger", 26, true));
                        case 1 ->
                                List.of(
                                        effect("speed", 120, false),
                                        effect("strength", 40, false),
                                        effect("haste", 75, false),
                                        effect("resistance", 60, false),
                                        effect("regeneration", 20, false));
                        case 2 ->
                                List.of(
                                        effect("speed", 120, false),
                                        effect("strength", 40, false),
                                        effect("haste", 75, false),
                                        effect("resistance", 60, false),
                                        effect("regeneration", 20, false),
                                        effect("weakness", 35, true),
                                        effect("slowness", 12, true),
                                        effect("blindness", 50, true));
                        default -> List.<TelemetryDto.Effect>of();
                    };
            var dto =
                    new TelemetryDto(
                            id,
                            health[i],
                            maximum[i],
                            i == 0 ? 8 : 0,
                            health[i] > 0,
                            18 - i,
                            armor[i],
                            player.level().dimension().identifier(),
                            player.getBlockX(),
                            player.getBlockY(),
                            player.getBlockZ(),
                            effects,
                            List.of(),
                            Optional.empty(), Optional.empty(), List.of());
            rows.add(
                    new PartyRowRenderer(
                            new PartyMemberRecord(id, names.get(i), i),
                            i == 0,
                            i == 0,
                            cache.skin(id),
                            i == names.size() - 1
                                    ? null
                                    : new ClientPartyCache.Row(dto, mc.level.getGameTime(), -400)));
        }
        return rows;
    }

    public void render(GuiGraphicsExtractor g, DeltaTracker tick) {
        var mc = Minecraft.getInstance();
        if (mc.options.hideGui
                || !ClientConfig.hudEnabled.get()
                || mc.screen instanceof HudLayoutScreen
                || mc.screen instanceof PartyConfigScreen
                || mc.screen instanceof PartyManageScreen) {
            return;
        }
        var rows =
                rows(
                        ClientConfig.showSelf.get(),
                        ClientConfig.selfFirst.get(),
                        ClientConfig.showOffline.get());
        if (rows.isEmpty()) {
            return;
        }
        draw(
                g,
                rows,
                ClientConfig.x.get(),
                ClientConfig.y.get(),
                ClientConfig.scale.get(),
                ClientConfig.showHunger.get(),
                ClientConfig.showArmor.get(),
                ClientConfig.showAvatar.get(),
                ClientConfig.effectMode.get());
    }

    /**
     * 按实际内容测量，最大缩放由窗口限制。返回的屏幕坐标直接用于鼠标命中。
     */
    public static Bounds draw(
            GuiGraphicsExtractor g,
            List<PartyRowRenderer> rows,
            double x,
            double y,
            double zoom,
            boolean hunger,
            boolean armor,
            boolean avatar,
            ClientConfig.EffectMode mode) {
        var lines = rows.stream().map(r -> r.measure(hunger, armor, avatar, mode)).toList();
        int w = lines.stream().mapToInt(PartyRowRenderer.Layout::width).max().orElseThrow();
        int h = lines.stream().mapToInt(PartyRowRenderer.Layout::height).sum();
        double scale =
                Math.min(zoom, Math.min((double) g.guiWidth() / w, (double) g.guiHeight() / h));
        int width = (int) Math.ceil(w * scale), height = (int) Math.ceil(h * scale);
        int left = (int) Math.round((g.guiWidth() - width) * x),
                top = (int) Math.round((g.guiHeight() - height) * y);
        g.pose().pushMatrix();
        g.pose().translate(left, top);
        g.pose().scale((float) scale, (float) scale);
        int offset = 0;
        for (var line : lines) {
            g.pose().pushMatrix();
            g.pose().translate(line.renderer().indent(), 0);
            line.renderer().draw(g, offset, line);
            g.pose().popMatrix();
            offset += line.height();
        }
        g.pose().popMatrix();
        return new Bounds(left, top, width, height, scale);
    }
}
