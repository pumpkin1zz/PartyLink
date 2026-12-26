package com.pumpkin1zz.partylink.client.screen;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * 高度由内容决定，父容器按固定次序停靠。高度为零时无间距、无控件。
 */
interface UiBox {
    int height();

    void place(int x, int y, int width);

    void draw(GuiGraphicsExtractor graphics);
}
