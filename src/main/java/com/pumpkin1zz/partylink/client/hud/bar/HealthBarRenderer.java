package com.pumpkin1zz.partylink.client.hud.bar;

import com.pumpkin1zz.partylink.api.client.*;

import net.minecraft.client.gui.GuiGraphicsExtractor;

final class HealthBarRenderer extends HeartBar {
    private final HudBarStyle style;

    HealthBarRenderer(ResourceBarView view, HudBarStyle style) {
        super(view);
        this.style = style;
    }

    int labelColor() { return stack.top().label; }

    int offset(long now, int index) {
        return style.low() && Math.floorMod(now / 90 + index * 7, 4) == 0 ? 1 : 0;
    }

    public void render(GuiGraphicsExtractor g, int top, long now) {
        long elapsed = now - style.damagedAt();
        boolean flash = elapsed < 400 && elapsed / 100 % 2 == 0;
        boolean blink = flash || style.low() && VitalAlert.criticalContainerBlink(now);
        int slots = Math.min(10, (int) Math.ceil(view.max() / 2));
        hearts(g, top, now, slots, style.heart(), "", flash, blink);
    }
}
