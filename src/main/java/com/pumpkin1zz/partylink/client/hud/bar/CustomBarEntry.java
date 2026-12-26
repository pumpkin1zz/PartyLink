package com.pumpkin1zz.partylink.client.hud.bar;

import com.pumpkin1zz.partylink.api.client.*;

import net.minecraft.client.gui.GuiGraphics;

record CustomBarEntry(ResourceBarView view, ResourceBarRenderer renderer) implements HudBarEntry {
    public BarSize measure() {
        return renderer.measure(view);
    }

    public void render(GuiGraphics g, int top, long now) {
        renderer.render(g, view, 0, top);
    }
}
