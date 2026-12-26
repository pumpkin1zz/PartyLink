package com.pumpkin1zz.partylink.api.client;

import net.minecraft.client.gui.GuiGraphics;

@FunctionalInterface
public interface MemberPortraitRenderer {
    void render(GuiGraphics graphics, PortraitContext context, int x, int y, int size);
}
