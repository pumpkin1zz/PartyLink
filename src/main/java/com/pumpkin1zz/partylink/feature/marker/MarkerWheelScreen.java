package com.pumpkin1zz.partylink.feature.marker;

import net.minecraft.client.input.MouseButtonEvent;
import com.pumpkin1zz.partylink.api.PartyColors;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.*;
import java.util.function.BooleanSupplier;

/**
 * 从正上方顺时针划分六个扇区。中心与底部取消槽松手或点击均仅关闭轮盘。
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
    private final BooleanSupplier held, inParty;
    private int hover = -1;

    public MarkerWheelScreen(
            LockedTarget target,
            KeyMapping key,
            BooleanSupplier held,
            BooleanSupplier inParty) {
        super(target.title());
        this.target = target;
        this.key = key;
        this.held = held;
        this.inParty = inParty;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int x, int y, float dt) {}

    private boolean enabled(int slot) {
        return slot == 3 || !target.empty();
    }

    private int slot(double x, double y) {
        double dx = x - width / 2, dy = y - height / 2;
        if (Math.hypot(dx, dy) < 22) return -1;
        int s = Math.floorMod((int) Math.round(Math.atan2(dx, -dy) * 3 / Math.PI), 6);
        return enabled(s) ? s : -1;
    }

    private void submit(int s) {
        if (s >= 0 && s != 3 && inParty.getAsBoolean() && enabled(s)) {
            var mark = Optional.of(SYMBOLS.get(s > 3 ? s - 1 : s));
            if (target.entityId() >= 0)
                ClientPacketDistributor.sendToServer(
                        new SetTargetMarkC2S(mark, target.entityId(), false));
            else ClientPacketDistributor.sendToServer(target.ping(mark));
        }
        onClose();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double x = event.x(), y = event.y();
        int button = event.button();
        if (button != 0) return false;
        submit(slot(x, y));
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        double x = event.x(), y = event.y();
        if (!key.matchesMouse(event)) return false;
        submit(slot(x, y));
        return true;
    }

    @Override
    public boolean keyReleased(net.minecraft.client.input.KeyEvent event) {
        if (!key.matches(event)) return false;
        submit(hover);
        return true;
    }

    @Override
    public void tick() {
        if (!inParty.getAsBoolean()) onClose();
        else if (!held.getAsBoolean()) submit(hover);
    }

    private record Wheel(Matrix3x2f pose, int hover) implements GuiElementRenderState {
        public RenderPipeline pipeline() {
            return RenderPipelines.GUI;
        }

        public TextureSetup textureSetup() {
            return TextureSetup.noTexture();
        }

        public ScreenRectangle bounds() {
            return new ScreenRectangle(-85, -85, 170, 170).transformMaxBounds(pose);
        }

        public ScreenRectangle scissorArea() {
            return null;
        }

        public void buildVertices(VertexConsumer buffer) {
            for (int i = 0; i < 6; i++) {
                double a = i * Math.PI / 3;
                arc(buffer, a, Math.PI / 6, 0, 40, 0xcd10151e);
                arc(buffer, a, .51, 42, 85, i == hover ? 0xffffffff : 0xab88909c);
                arc(buffer, a, .494, 43, 84, i == hover ? 0xff506277 : 0xff202732);
            }
        }

        private void arc(VertexConsumer buffer, double center, double half, int inner, int outer, int color) {
            for (int i = 0; i < 20; i++) {
                double a = center - half + 2 * half * i / 20, b = a + half / 10;
                float x = (float) Math.sin(a),
                        y = -(float) Math.cos(a),
                        u = (float) Math.sin(b),
                        v = -(float) Math.cos(b);
                buffer.addVertexWith2DPose(pose, x * outer, y * outer).setColor(color);
                buffer.addVertexWith2DPose(pose, x * inner, y * inner).setColor(color);
                buffer.addVertexWith2DPose(pose, u * inner, v * inner).setColor(color);
                buffer.addVertexWith2DPose(pose, u * outer, v * outer).setColor(color);
            }
        }
    }

    @Override
    public void mouseMoved(double x, double y) {
        hover = slot(x, y);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float dt) {

        g.pose().pushMatrix();
        g.pose().translate(width / 2, height / 2);
        g.submitGuiElementRenderState(new Wheel(new Matrix3x2f(g.pose()), hover));
        int color = PartyColors.of(minecraft.player.getUUID());
        for (int i = 0; i < 6; i++) {
            double a = i * Math.PI / 3;
            int x = (int) Math.round(63 * Math.sin(a)), y = (int) Math.round(-63 * Math.cos(a));
            if (i == 3)
                g.centeredText(
                        font,
                        Component.translatable("rps.marker.cancel"),
                        x,
                        y - 4,
                        0xffffffff);
            else {
                boolean active = enabled(i);
                MarkerOverlayLayer.icon(
                        g,
                        MarkerOverlayLayer.sprite(SYMBOLS.get(i > 3 ? i - 1 : i)),
                        x,
                        y,
                        active ? color : 0xff737373,
                        active ? 1 : .55f);
            }
        }
        float scale = Math.min(1, 72f / Math.max(1, font.width(title)));
        g.pose().pushMatrix();
        g.pose().scale(scale, scale);
        g.centeredText(font, title, 0, Math.round(-10 / scale), 0xffffffff);
        g.pose().popMatrix();
        g.centeredText(
                font,
                Component.translatable(
                        target.empty()
                                ? "rps.marker.cancel"
                                : target.entityId() >= 0 ? "rps.marker.mark" : "rps.marker.ping"),
                0,
                4,
                0xffb5cedf);
        g.pose().popMatrix();
    }
}
