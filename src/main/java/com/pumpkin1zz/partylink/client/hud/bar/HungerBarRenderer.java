package com.pumpkin1zz.partylink.client.hud.bar;

import com.pumpkin1zz.partylink.api.client.*;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

record HungerBarRenderer(ResourceBarView view, HudBarStyle style) implements HudBarEntry {
    private static final ResourceBarRenderer NORMAL = strip("");
    private static final ResourceBarRenderer HUNGER = strip("_hunger");

    private static ResourceBarRenderer strip(String suffix) {
        return ResourceBarRenderer.iconStrip(
                ResourceLocation.withDefaultNamespace("hud/food_empty" + suffix),
                ResourceLocation.withDefaultNamespace("hud/food_half" + suffix),
                ResourceLocation.withDefaultNamespace("hud/food_full" + suffix));
    }

    public BarSize measure() {
        return NORMAL.measure(view);
    }

    public void render(GuiGraphics g, int top, long now) {
        (style.has("hunger") ? HUNGER : NORMAL).render(g, view, 0, top);
    }
}
