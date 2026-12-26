package com.pumpkin1zz.partylink.api.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

public interface ResourceBarRenderer {
    BarSize measure(ResourceBarView bar);
    void render(GuiGraphics graphics, ResourceBarView bar, int x, int y);

    static ResourceBarRenderer solid() {
        return SolidBarRenderer.INSTANCE;
    }

    static ResourceBarRenderer iconStrip(ResourceLocation empty, ResourceLocation half, ResourceLocation full) {
        return iconStrip(empty, half, full, 10);
    }

    static ResourceBarRenderer iconStrip(ResourceLocation empty, ResourceLocation half, ResourceLocation full, int icons) {
        return new IconStripBarRenderer(empty, half, full, icons);
    }
}
