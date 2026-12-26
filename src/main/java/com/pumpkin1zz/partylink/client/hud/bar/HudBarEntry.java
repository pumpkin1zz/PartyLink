package com.pumpkin1zz.partylink.client.hud.bar;

import com.pumpkin1zz.partylink.api.client.*;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

public interface HudBarEntry {
    ResourceBarView view();
    BarSize measure();
    void render(GuiGraphics g, int top, long now);

    default ResourceLocation id() { return view().id(); }
}
