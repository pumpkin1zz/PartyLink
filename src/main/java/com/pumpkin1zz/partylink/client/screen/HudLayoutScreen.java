package com.pumpkin1zz.partylink.client.screen;

import net.minecraft.client.input.MouseButtonEvent;
import com.pumpkin1zz.partylink.client.hud.*;
import com.pumpkin1zz.partylink.config.ClientConfig;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.*;

/**
 * 排版工作台只修改草稿。示例不写入队伍缓存，保存后正式 HUD 使用相同的屏幕剩余空间比例。
 */
public final class HudLayoutScreen extends Screen {
    private final Screen parent;
    private final PartyListHudLayer hud;
    private final PartyConfigScreen.HudDraft draft;
    private double x, y, zoom;
    private boolean preview;
    private Button previewButton;
    private PartyListHudLayer.Bounds bounds;
    private double offsetX, offsetY;
    private boolean dragging;
    private int left, top;
    private static final int ISLAND = 304, HEIGHT = 26;

    public HudLayoutScreen(Screen parent, PartyListHudLayer hud) {
        this(parent, hud, new PartyConfigScreen.HudDraft());
    }

    HudLayoutScreen(Screen parent, PartyListHudLayer hud, PartyConfigScreen.HudDraft draft) {
        super(text("layout"));
        this.draft = draft;
        x = draft.x;
        y = draft.y;
        zoom = draft.scale;
        this.parent = parent;
        this.hud = hud;
    }

    private static Component text(String key) {
        return Component.translatable("rps." + key);
    }

    private Button add(int x, int width, Component label, Runnable action) {
        return addRenderableWidget(
                Button.builder(label, b -> action.run())
                        .bounds(left + x, top + 5, width, 16)
                        .build());
    }

    protected void init() {
        left = (width - ISLAND) / 2;
        top = height - HEIGHT - 5;
        previewButton =
                add(
                        6,
                        64,
                        Component.translatable("rps.preview", text("real")),
                        () -> preview = !preview);
        add(74, 18, Component.literal("−"), () -> scale(-1));
        add(128, 18, Component.literal("+"), () -> scale(1));
        add(150, 46, text("reset"), this::reset);
        add(200, 46, Component.translatable("gui.cancel"), this::onClose);
        add(250, 48, text("save"), this::save);
    }

    private void reset() {
        x = ClientConfig.x.getDefault();
        y = ClientConfig.y.getDefault();
        zoom = ClientConfig.scale.getDefault();
    }

    /**
     * 设置页拥有整个草稿，管理页直达时只提交几何参数。取消时两个入口都不改动原值。
     */
    private void save() {
        draft.x = x;
        draft.y = y;
        draft.scale = zoom;
        if (parent instanceof PartyManageScreen) {
            draft.savePosition();
            ClientConfig.SPEC.save();
        }
        onClose();
    }

    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
        g.fill(0, 0, width, height, 0x5004101f);
        var rows =
                !preview
                        ? hud.rows(draft.self, draft.first, draft.offline)
                        : List.<PartyRowRenderer>of();
        // 无真实可见行时也使用实际示例人数，避免隐藏离线队员后仍显示六人。
        boolean showingExamples = rows.isEmpty();
        if (showingExamples) {
            rows = hud.examples(draft.offline);
        }
        previewButton.setMessage(
                Component.translatable(
                        "rps.preview",
                        showingExamples
                                ? Component.translatable("rps.exampleCount", rows.size())
                                : text("real")));
        bounds =
                PartyListHudLayer.draw(
                        g, rows, x, y, zoom, draft.hunger, draft.armor, draft.avatar, draft.mode);
        if (dragging) {
            g.outline(8, 8, width - 16, height - 16, 0x99ffffff);
            for (int i = 8; i < width - 8; i += 7) {
                if (bounds.contains(i, height / 2) || bounds.contains(i + 3, height / 2)) {
                    continue;
                }
                g.fill(i, height / 2, i + 4, height / 2 + 1, 0x99f1f5ff);
            }
            for (int i = 8; i < height - 8; i += 7) {
                if (bounds.contains(width / 2, i) || bounds.contains(width / 2, i + 3)) {
                    continue;
                }
                g.fill(width / 2, i, width / 2 + 1, i + 4, 0x99f1f5ff);
            }
        }
        g.outline(
                bounds.x() - 1,
                bounds.y() - 1,
                bounds.width() + 2,
                bounds.height() + 2,
                0xbbffffff);
        String label =
                "X "
                        + Math.round(x * 100)
                        + "% · Y "
                        + Math.round(y * 100)
                        + "% · "
                        + Math.round(bounds.scale() * 100)
                        + "%";
        int lx = Math.min(bounds.x(), width - font.width(label) - 7);
        int ly = bounds.y() >= 13 ? bounds.y() - 12 : bounds.y() + bounds.height() + 1;
        g.fill(lx, ly, lx + font.width(label) + 7, ly + 11, 0x99000000);
        g.text(font, label, lx + 3, ly + 2, 0xffffffff);
        int dock =
                bounds.y() + bounds.height() > height - HEIGHT - 5 && bounds.y() > HEIGHT + 5
                        ? 5
                        : height - HEIGHT - 5;
        if (top != dock) {
            for (var widget : children()) {
                var button = (Button) widget;
                button.setY(button.getY() + dock - top);
            }
            top = dock;
        }
        g.fill(left, top, left + ISLAND, top + HEIGHT, 0x94000000);
        g.outline(left, top, ISLAND, HEIGHT, 0x33ffffff);
        g.centeredText(font, Math.round(zoom * 100) + "%", left + 110, top + 9, 0xffffffff);
    }

    private void scale(double step) {
        zoom = Math.clamp(Math.round(zoom * 20 + step) / 20.0, .5, 1.5);
    }

    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        scale(Math.signum(dy));
        return true;
    }

    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        int button = event.button();
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (button != 0 || !bounds.contains(mx, my)) {
            return false;
        }
        dragging = true;
        offsetX = mx - bounds.x();
        offsetY = my - bounds.y();
        return true;
    }

    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = false;
        return super.mouseReleased(event);
    }

    /**
     * 用抓取点还原左上角。中心对齐等价于平分可移动余量，满轴时保留原锚点。
     */
    private static double snap(double position, int space) {
        if (Math.abs(position - space * .5) <= 6) {
            return .5;
        }
        if (Math.abs(position - 8) <= 6) {
            position = 8;
        } else if (Math.abs(position - space + 8) <= 6) {
            position = space - 8;
        }
        return Math.clamp(position / space, 0, 1);
    }

    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        double mx = event.x(), my = event.y();
        if (!dragging) {
            return super.mouseDragged(event, dx, dy);
        }
        if (width > bounds.width()) {
            x = snap(mx - offsetX, width - bounds.width());
        }
        if (height > bounds.height()) {
            y = snap(my - offsetY, height - bounds.height());
        }
        return true;
    }

    public void onClose() {
        minecraft.setScreen(parent);
    }

    public boolean isPauseScreen() {
        return false;
    }
}
