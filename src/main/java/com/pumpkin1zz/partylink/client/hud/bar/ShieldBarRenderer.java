package com.pumpkin1zz.partylink.client.hud.bar;

import com.pumpkin1zz.partylink.api.client.*;

import net.minecraft.client.gui.GuiGraphicsExtractor;

final class ShieldBarRenderer extends HeartBar {
    ShieldBarRenderer(ResourceBarView view) {
        super(view);
    }

    int labelColor() { return 0xffffd674; }

    public void render(GuiGraphicsExtractor g, int top, long now) {
        int slots = Math.min(10, (int) Math.ceil(view.current() / 2));
        hearts(g, top, now, slots, "absorbing_", "absorbing_", false, false);
    }
}
