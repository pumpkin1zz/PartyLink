package com.pumpkin1zz.partylink.api.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;

@FunctionalInterface
public interface MemberPortraitRenderer {
    void render(GuiGraphicsExtractor graphics, PortraitContext context, int x, int y, int size);
}
