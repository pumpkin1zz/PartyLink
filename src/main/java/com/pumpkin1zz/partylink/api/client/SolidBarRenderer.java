package com.pumpkin1zz.partylink.api.client;

import net.minecraft.client.gui.GuiGraphics;

enum SolidBarRenderer implements ResourceBarRenderer {
    INSTANCE;

    public BarSize measure(ResourceBarView bar) {
        return new BarSize(56, 4);
    }

    public void render(GuiGraphics g, ResourceBarView bar, int x, int y) {
        int width = measure(bar).width();
        g.fill(x, y, x + width, y + 3, 0xdd0b1017);
        g.fill(x, y, x + Math.round(width * Math.min(1, bar.current() / bar.max())), y + 3,
                0xff000000 | bar.colorRgb());
    }
}
