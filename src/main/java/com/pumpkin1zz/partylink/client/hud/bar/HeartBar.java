package com.pumpkin1zz.partylink.client.hud.bar;

import net.minecraft.client.renderer.RenderPipelines;
import com.pumpkin1zz.partylink.api.client.*;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

import java.util.Locale;

abstract class HeartBar implements HudBarEntry {
    private static final float SCALE = .68f, MULT = .72f;
    private static final int STRIP = 81;
    final ResourceBarView view;
    final HeartStack stack;

    HeartBar(ResourceBarView view) {
        this.view = view;
        this.stack = HeartStack.of(view.current());
    }

    public ResourceBarView view() {
        return view;
    }

    public BarSize measure() {
        int width = (int) Math.ceil(STRIP * SCALE);
        if (stack.layer() > 1) width += 3 + (int) Math.ceil(Minecraft.getInstance().font.width(stack.multiplier()) * MULT);
        return new BarSize(width, 7);
    }

    private static void icon(GuiGraphicsExtractor g, String path, int x, int y) {
        g.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace("hud/" + path), x, y, 9, 9);
    }

    private static void text(GuiGraphicsExtractor g, String value, int x, int y, float scale, int color) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.text(Minecraft.getInstance().font, value, 0, 0, color);
        g.pose().popMatrix();
    }

    private static void beginStrip(GuiGraphicsExtractor g, int top) {
        g.pose().pushMatrix();
        g.pose().translate(0, top);
        g.pose().scale(SCALE, SCALE);
    }

    abstract int labelColor();

    int offset(long now, int index) { return 0; }

    void hearts(GuiGraphicsExtractor g, int top, long now, int slots, String special, String under,
            boolean damageFlash, boolean containerBlink) {
        beginStrip(g, top);
        for (int i = 0; i < slots; i++) {
            int x = i * 8;
            int dy = offset(now, i);
            icon(g, containerBlink ? "heart/container_blinking" : "heart/container", x, dy);
            if (stack.layer() > 1) {
                heartIcon(g, stack.below(), under, false, damageFlash, x, dy);
            }
            int remaining = stack.points() - i * 2;
            if (remaining > 0) {
                heartIcon(g, stack.top(), special, remaining == 1, damageFlash, x, dy);
            }
        }
        g.pose().popMatrix();
        if (stack.layer() > 1) {
            text(
                    g,
                    stack.multiplier(),
                    (int) Math.ceil(STRIP * SCALE) + 3,
                    top,
                    MULT,
                    labelColor());
        }
    }

    private static void heartIcon(
            GuiGraphicsExtractor g,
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
                    Identifier.fromNamespaceAndPath(
                            "rps", "heart_" + palette.name().toLowerCase(Locale.ROOT) + "_" + part);
            g.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, y, 9, 9);
        }
    }

}
