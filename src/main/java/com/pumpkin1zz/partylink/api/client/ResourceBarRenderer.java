package com.pumpkin1zz.partylink.api.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

public interface ResourceBarRenderer {
    BarSize measure(ResourceBarView bar);
    void render(GuiGraphicsExtractor graphics, ResourceBarView bar, int x, int y);

    static ResourceBarRenderer solid() {
        return SolidBarRenderer.INSTANCE;
    }

    static ResourceBarRenderer iconStrip(Identifier empty, Identifier half, Identifier full) {
        return iconStrip(empty, half, full, 10);
    }

    static ResourceBarRenderer iconStrip(Identifier empty, Identifier half, Identifier full, int icons) {
        return new IconStripBarRenderer(empty, half, full, icons);
    }
}
