package com.pumpkin1zz.partylink.client.hud.bar;

import com.pumpkin1zz.partylink.api.client.*;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

record ArmorBarRenderer(ResourceBarView view) implements HudBarEntry {
    private static final ResourceBarRenderer ICONS = ResourceBarRenderer.iconStrip(
            Identifier.withDefaultNamespace("hud/armor_empty"),
            Identifier.withDefaultNamespace("hud/armor_half"),
            Identifier.withDefaultNamespace("hud/armor_full"));

    public BarSize measure() {
        return ICONS.measure(view);
    }

    public void render(GuiGraphicsExtractor g, int top, long now) {
        ICONS.render(g, view, 0, top);
    }
}
