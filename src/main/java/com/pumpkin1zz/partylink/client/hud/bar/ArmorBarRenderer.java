package com.pumpkin1zz.partylink.client.hud.bar;

import com.pumpkin1zz.partylink.api.client.*;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

record ArmorBarRenderer(ResourceBarView view) implements HudBarEntry {
    private static final ResourceBarRenderer ICONS = ResourceBarRenderer.iconStrip(
            ResourceLocation.withDefaultNamespace("hud/armor_empty"),
            ResourceLocation.withDefaultNamespace("hud/armor_half"),
            ResourceLocation.withDefaultNamespace("hud/armor_full"));

    public BarSize measure() {
        return ICONS.measure(view);
    }

    public void render(GuiGraphics g, int top, long now) {
        ICONS.render(g, view, 0, top);
    }
}
