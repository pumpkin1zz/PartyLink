package com.pumpkin1zz.partylink.api.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

record IconStripBarRenderer(ResourceLocation empty, ResourceLocation half, ResourceLocation full, int icons)
        implements ResourceBarRenderer {
    static final float SCALE = .68f;

    IconStripBarRenderer {
        if (icons < 1) throw new IllegalArgumentException("icons");
    }

    public BarSize measure(ResourceBarView bar) {
        return new BarSize((int) Math.ceil((8.0 * icons + 1) * SCALE), 7);
    }

    public void render(GuiGraphics g, ResourceBarView bar, int x, int y) {
        int points = (int) Math.ceil(Math.min(1, (double)bar.current() / bar.max()) * icons * 2);
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(SCALE, SCALE, 1);
        for (int i = 0; i < icons; i++) {
            g.blitSprite(empty, i * 8, 0, 9, 9);
            int left = points - 2 * i;
            if (left > 0) g.blitSprite(left == 1 ? half : full, i * 8, 0, 9, 9);
        }
        g.pose().popPose();
    }
}
