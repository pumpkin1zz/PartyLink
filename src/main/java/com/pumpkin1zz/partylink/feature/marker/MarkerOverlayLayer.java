package com.pumpkin1zz.partylink.feature.marker;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import com.pumpkin1zz.partylink.api.PartyColors;

import net.minecraft.Util;
import net.minecraft.client.*;
import net.minecraft.client.gui.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import org.joml.Matrix4f;

import java.util.*;

/**
 * 世界渲染结束前复制相机与矩阵，避免 HUD 阶段使用已经切换的正交投影。
 * 标记快照整体替换，动画按接收时的剩余寿命推进。
 */
public final class MarkerOverlayLayer implements LayeredDraw.Layer {
    private SyncMarkersS2C data = new SyncMarkersS2C(List.of(), List.of());
    private long received;
    private Vec3 camera;
    private final Matrix4f view = new Matrix4f(), projection = new Matrix4f();

    void receive(SyncMarkersS2C packet) {
        data = packet;
        received = Util.getMillis();
    }

    void reset() {
        camera = null;
        receive(new SyncMarkersS2C(List.of(), List.of()));
    }

    void capture(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        camera = event.getCamera().getPosition();
        view.set(event.getModelViewMatrix());
        projection.set(event.getProjectionMatrix());
    }

    static ResourceLocation sprite(TargetMark mark) {
        return ResourceLocation.fromNamespaceAndPath("rps", "mark_" + mark.id);
    }

    private ScreenProjection project(GuiGraphics g, Vec3 pos) {
        var d = pos.subtract(camera);
        return ScreenProjection.project(
                d.x, d.y, d.z, view, projection, g.guiWidth(), g.guiHeight(), 26);
    }

    /**
     * 以 1:1 整数像素绘制灰度模板精灵并按指定 RGB 着色，绘完立即复位全局着色。
     */
    static void icon(
            GuiGraphics g, ResourceLocation id, float x, float y, int argb, float alpha) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor(
                ((argb >>> 16) & 0xff) / 255f,
                ((argb >>> 8) & 0xff) / 255f,
                (argb & 0xff) / 255f,
                alpha);
        g.blitSprite(id, Math.round(x) - 8, Math.round(y) - 8, 16, 16);
        g.setColor(1, 1, 1, 1);
    }

    @Override
    public void render(GuiGraphics g, DeltaTracker dt) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.options.hideGui || camera == null) return;
        String dim = mc.level.dimension().location().toString();
        long now = Util.getMillis();
        float partial = dt.getGameTimeDeltaPartialTick(false);
        for (var m : data.marks()) {
            if (!dim.equals(m.dimension())) continue;
            var e = mc.level.getEntity(m.entityId());
            if (e == null || !e.isAlive() || !e.getUUID().equals(m.uuid())) continue;
            var pos = e.getPosition(partial).add(0, e.getBbHeight() + .55, 0);
            var point = project(g, pos);
            if (!point.onScreen()) continue;
            boolean visible =
                    mc.level
                                    .clip(
                                            new ClipContext(
                                                    camera,
                                                    pos,
                                                    ClipContext.Block.VISUAL,
                                                    ClipContext.Fluid.NONE,
                                                    mc.player))
                                    .getType()
                            == HitResult.Type.MISS;
            icon(
                    g,
                    sprite(m.mark()),
                    point.x(),
                    point.y(),
                    PartyColors.of(m.ownerId()),
                    visible ? 1 : .55f);
        }
        for (var p : data.pings()) {
            long left = p.remaining() - (now - received);
            if (left <= 0 || !dim.equals(p.dimension())) continue;
            var pos = new Vec3(p.x(), p.y(), p.z());
            var entity = p.kind() == PingKind.TARGET ? mc.level.getEntity(p.entityId()) : null;
            String name;
            if (entity != null) {
                pos = entity.getPosition(partial).add(0, entity.getBbHeight() * .65, 0);
                name = entity.getDisplayName().getString();
            } else {
                var label = p.label();
                name =
                        label.translated()
                                ? Component.translatable(label.value()).getString()
                                : label.value();
            }
            var point = project(g, pos);
            boolean bottom = !point.onScreen() && point.y() >= g.guiHeight() - 27;
            // 底边正中还要给快捷栏和生存属性让位，箭尖与标签分别放在图标外、内两侧。
            if (bottom && Math.abs(point.x() - g.guiWidth() / 2f) < 108) {
                int reserved = mc.gameMode.canHurtPlayer() ? 72 : 41;
                point =
                        new ScreenProjection(
                                false, point.x(), g.guiHeight() - reserved, point.angle());
            }
            float alpha = Math.min(1, left / 800f);
            var id =
                    p.symbol()
                            .map(MarkerOverlayLayer::sprite)
                            .orElseGet(
                                    () ->
                                            ResourceLocation.fromNamespaceAndPath(
                                                    "rps",
                                                    p.kind() == PingKind.TARGET
                                                            ? "ping_target"
                                                            : "ping_location"));
            int color = PartyColors.of(p.senderId());
            icon(g, id, point.x(), point.y(), color, alpha);
            if (!point.onScreen()) arrow(g, point, color, alpha);
            String distance = Math.round(camera.distanceTo(pos)) + "m";
            name =
                    mc.font.plainSubstrByWidth(
                            name,
                            Math.min(120, g.guiWidth() - mc.font.width(" · " + distance) - 12));
            String text = name.isBlank() ? distance : name + " · " + distance;
            int w = mc.font.width(text),
                    x = Mth.clamp(Math.round(point.x()) - w / 2 - 1, 5, g.guiWidth() - w - 7);
            int y =
                    Math.round(point.y())
                            + (bottom || point.y() > g.guiHeight() - 36 ? -21 : 10);
            g.fill(x - 2, y - 1, x, y + 9, ((int) (alpha * 255) << 24) | (color & 0xffffff));
            g.fill(x, y - 1, x + w + 4, y + 9, (int) (alpha * 170) << 24);
            if (alpha > .02f)
                g.drawString(mc.font, text, x + 2, y, ((int) (alpha * 255) << 24) | 0xffffff);
        }
    }

    /**
     * 箭尖朝向安全框外侧，留出标签所需的内侧空间。
     */
    private static void arrow(GuiGraphics g, ScreenProjection p, int color, float alpha) {
        g.pose().pushPose();
        g.pose().translate(p.x(), p.y(), 0);
        g.pose().mulPose(Axis.ZP.rotation((float) p.angle()));
        for (int i = 0; i < 7; i++) {
            int h = 6 - i;
            g.fill(9 + i, -h, 10 + i, h + 1, ((int) (alpha * 255) << 24) | (color & 0xffffff));
        }
        g.pose().popPose();
    }
}
