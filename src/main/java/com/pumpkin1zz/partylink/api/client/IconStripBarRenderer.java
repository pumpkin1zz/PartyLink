package com.pumpkin1zz.partylink.api.client;

import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

record IconStripBarRenderer(Identifier empty, Identifier half, Identifier full, int icons)
        implements ResourceBarRenderer {
    static final float SCALE = .68f;

    IconStripBarRenderer {
        if (icons < 1) throw new IllegalArgumentException("icons");
    }

    public BarSize measure(ResourceBarView bar) {
        return new BarSize((int) Math.ceil((8.0 * icons + 1) * SCALE), 7);
    }

    public void render(GuiGraphicsExtractor g, ResourceBarView bar, int x, int y) {
        int points = (int) Math.ceil(Math.min(1, (double)bar.current() / bar.max()) * icons * 2);
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(SCALE, SCALE);
        for (int i = 0; i < icons; i++) {
            g.blitSprite(RenderPipelines.GUI_TEXTURED, empty, i * 8, 0, 9, 9);
            int left = points - 2 * i;
            if (left > 0) g.blitSprite(RenderPipelines.GUI_TEXTURED, left == 1 ? half : full, i * 8, 0, 9, 9);
        }
        g.pose().popMatrix();
    }
}
