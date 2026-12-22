package com.pumpkin1zz.partylink.feature.marker;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.*;
import java.util.function.BooleanSupplier;

/**
 * 从正上方顺时针划分六个扇区。中心松手取消，点击与松键共用同一命中判定。
 */
public final class MarkerWheelScreen extends Screen {
    private static final List<TargetMark> SYMBOLS =
            List.of(
                    TargetMark.ONE,
                    TargetMark.TWO,
                    TargetMark.THREE,
                    TargetMark.STAR,
                    TargetMark.STOP);
    private final LockedTarget target;
    private final KeyMapping key;
    private final BooleanSupplier held, inParty, hasEntries;
    private int hover = -1;

    public MarkerWheelScreen(
            LockedTarget target,
            KeyMapping key,
            BooleanSupplier held,
            BooleanSupplier inParty,
            BooleanSupplier hasEntries) {
        super(target.title());
        this.target = target;
        this.key = key;
        this.held = held;
        this.inParty = inParty;
        this.hasEntries = hasEntries;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int x, int y, float dt) {}

    private boolean enabled(int slot) {
        return slot == 3 ? target.entityId() >= 0 || hasEntries.getAsBoolean() : !target.empty();
    }

    private int slot(double x, double y) {
        double dx = x - width / 2, dy = y - height / 2;
        if (Math.hypot(dx, dy) < 22) return -1;
        int s = Math.floorMod((int) Math.round(Math.atan2(dx, -dy) * 3 / Math.PI), 6);
        return enabled(s) ? s : -1;
    }

    private void submit(int s) {
        if (s >= 0 && inParty.getAsBoolean() && enabled(s)) {
            if (s == 3)
                PacketDistributor.sendToServer(
                        new SetTargetMarkC2S(Optional.empty(), target.entityId(), true));
            else {
                var mark = Optional.of(SYMBOLS.get(s > 3 ? s - 1 : s));
                if (target.entityId() >= 0)
                    PacketDistributor.sendToServer(
                            new SetTargetMarkC2S(mark, target.entityId(), false));
                else PacketDistributor.sendToServer(target.ping(mark));
            }
        }
        onClose();
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button != 0) return false;
        submit(slot(x, y));
        return true;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if (!key.matchesMouse(button)) return false;
        submit(slot(x, y));
        return true;
    }

    @Override
    public boolean keyReleased(int code, int scan, int mods) {
        if (!key.matches(code, scan)) return false;
        submit(hover);
        return true;
    }

    @Override
    public void tick() {
        if (!inParty.getAsBoolean()) onClose();
        else if (!held.getAsBoolean()) submit(hover);
    }

    /**
     * 共享原版 GUI 顶点缓冲，一次提交六瓣环底与内外细边，不绘制全屏遮罩。
     */
    private void arc(GuiGraphics g, double center, double half, int inner, int outer, int color) {
        var buffer = g.bufferSource().getBuffer(RenderType.gui());
        var pose = g.pose().last().pose();
        for (int i = 0; i < 20; i++) {
            double a = center - half + 2 * half * i / 20, b = a + half / 10;
            float x = (float) Math.sin(a),
                    y = -(float) Math.cos(a),
                    u = (float) Math.sin(b),
                    v = -(float) Math.cos(b);
            buffer.addVertex(pose, x * outer, y * outer, 0).setColor(color);
            buffer.addVertex(pose, x * inner, y * inner, 0).setColor(color);
            buffer.addVertex(pose, u * inner, v * inner, 0).setColor(color);
            buffer.addVertex(pose, u * outer, v * outer, 0).setColor(color);
        }
    }

    @Override
    public void mouseMoved(double x, double y) {
        hover = slot(x, y);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float dt) {

        g.pose().pushPose();
        g.pose().translate(width / 2, height / 2, 0);
        for (int i = 0; i < 6; i++) {
            double a = i * Math.PI / 3;
            arc(g, a, Math.PI / 6, 0, 40, 0xcd10151e);
            arc(g, a, .51, 42, 85, i == hover ? 0xffffffff : 0xab88909c);
            arc(g, a, .494, 43, 84, i == hover ? 0xff506277 : 0xff202732);
        }
        g.flush();
        for (int i = 0; i < 6; i++) {
            double a = i * Math.PI / 3;
            int x = (int) Math.round(63 * Math.sin(a)), y = (int) Math.round(-63 * Math.cos(a));
            if (i == 3)
                g.drawCenteredString(
                        font,
                        Component.translatable(
                                target.entityId() >= 0
                                        ? "rps.marker.clear"
                                        : "rps.marker.clear_all"),
                        x,
                        y - 4,
                        enabled(i) ? 0xffffffff : 0xff858993);
            else {
                if (!enabled(i)) g.setColor(.45f, .45f, .45f, .55f);
                g.blitSprite(
                        MarkerOverlayLayer.sprite(SYMBOLS.get(i > 3 ? i - 1 : i)),
                        x - 8,
                        y - 8,
                        16,
                        16);
                g.setColor(1, 1, 1, 1);
            }
        }
        float scale = Math.min(1, 72f / Math.max(1, font.width(title)));
        g.pose().pushPose();
        g.pose().scale(scale, scale, 1);
        g.drawCenteredString(font, title, 0, Math.round(-10 / scale), 0xffffffff);
        g.pose().popPose();
        g.drawCenteredString(
                font,
                Component.translatable(
                        target.empty()
                                ? "rps.marker.cancel"
                                : target.entityId() >= 0 ? "rps.marker.mark" : "rps.marker.ping"),
                0,
                4,
                0xffb5cedf);
        g.pose().popPose();
    }
}
