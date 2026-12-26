package com.pumpkin1zz.partylink.client.hud.bar;

import com.pumpkin1zz.partylink.api.client.*;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

public interface HudBarEntry {
    ResourceBarView view();
    BarSize measure();
    void render(GuiGraphicsExtractor g, int top, long now);

    default Identifier id() { return view().id(); }
}
