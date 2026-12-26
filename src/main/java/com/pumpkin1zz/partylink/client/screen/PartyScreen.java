package com.pumpkin1zz.partylink.client.screen;

import net.minecraft.client.renderer.RenderPipelines;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * 背景沿用原版屏幕的全景、模糊与菜单暗化。分隔线按原版滚动列表的纹理尺寸平铺。
 */
abstract class PartyScreen extends Screen {
    protected int mouseX, mouseY;
    protected static final int FOOTER = 38;

    PartyScreen(Component title) {
        super(title);
    }

    protected void background(GuiGraphicsExtractor g, int mx, int my, float tick, int header) {
        super.extractBackground(g, mx, my, tick);
        mouseX = mx;
        mouseY = my;
        boolean menu = minecraft.level == null;
        g.blit(RenderPipelines.GUI_TEXTURED,
                menu ? HEADER_SEPARATOR : INWORLD_HEADER_SEPARATOR,
                0,
                header - 2,
                0f,
                0f,
                width,
                2,
                32,
                2);
        g.blit(RenderPipelines.GUI_TEXTURED,
                menu ? FOOTER_SEPARATOR : INWORLD_FOOTER_SEPARATOR,
                0,
                height - FOOTER,
                0f,
                0f,
                width,
                2,
                32,
                2);
    }

    protected void card(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        boolean hot = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        g.fill(x, y, x + w, y + h, hot ? 0x58000000 : 0x38000000);
        g.fill(x, y + h - 1, x + w, y + h, 0x1fffffff);
    }
}
