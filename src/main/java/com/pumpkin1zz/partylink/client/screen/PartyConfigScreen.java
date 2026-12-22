package com.pumpkin1zz.partylink.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import com.pumpkin1zz.partylink.client.hud.PartyListHudLayer;
import com.pumpkin1zz.partylink.client.state.ClientPartyCache;
import com.pumpkin1zz.partylink.config.ClientConfig;
import com.pumpkin1zz.partylink.config.ServerConfig;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.*;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/**
 * 两个页签各自持有草稿，重建控件或从排版页返回时不重读配置。
 * 世界规则仅在整合服已加载当前存档的配置时创建和提交。
 */
public final class PartyConfigScreen extends PartyScreen {
    static final class HudDraft {
        boolean enabled = ClientConfig.hudEnabled.get(),
                self = ClientConfig.showSelf.get(),
                first = ClientConfig.selfFirst.get(),
                offline = ClientConfig.showOffline.get(),
                avatar = ClientConfig.showAvatar.get(),
                hunger = ClientConfig.showHunger.get(),
                armor = ClientConfig.showArmor.get();
        ClientConfig.EffectMode mode = ClientConfig.effectMode.get();
        double x = ClientConfig.x.get(), y = ClientConfig.y.get(), scale = ClientConfig.scale.get();

        void reset() {
            enabled = ClientConfig.hudEnabled.getDefault();
            self = ClientConfig.showSelf.getDefault();
            first = ClientConfig.selfFirst.getDefault();
            offline = ClientConfig.showOffline.getDefault();
            avatar = ClientConfig.showAvatar.getDefault();
            mode = ClientConfig.effectMode.getDefault();
            hunger = ClientConfig.showHunger.getDefault();
            armor = ClientConfig.showArmor.getDefault();
            x = ClientConfig.x.getDefault();
            y = ClientConfig.y.getDefault();
            scale = ClientConfig.scale.getDefault();
        }

        void savePosition() {
            ClientConfig.x.set(x);
            ClientConfig.y.set(y);
            ClientConfig.scale.set(scale);
        }

        void save() {
            savePosition();
            ClientConfig.hudEnabled.set(enabled);
            ClientConfig.showSelf.set(self);
            ClientConfig.selfFirst.set(first);
            ClientConfig.showOffline.set(offline);
            ClientConfig.showAvatar.set(avatar);
            ClientConfig.effectMode.set(mode);
            ClientConfig.showHunger.set(hunger);
            ClientConfig.showArmor.set(armor);
            ClientConfig.SPEC.save();
        }
    }

    private static final class Rules {
        int members = ServerConfig.maxMembers.get(),
                seconds = ServerConfig.inviteSeconds.get(),
                ticks = ServerConfig.sampleTicks.get();
        boolean friendlyFire = ServerConfig.defaultFriendlyFire.get();
        boolean invites = ServerConfig.memberInvites.get();

        void reset() {
            members = ServerConfig.maxMembers.getDefault();
            seconds = ServerConfig.inviteSeconds.getDefault();
            ticks = ServerConfig.sampleTicks.getDefault();
            friendlyFire = ServerConfig.defaultFriendlyFire.getDefault();
            invites = ServerConfig.memberInvites.getDefault();
        }

        void save() {
            ServerConfig.maxMembers.set(members);
            ServerConfig.inviteSeconds.set(seconds);
            ServerConfig.memberInvites.set(invites);
            ServerConfig.sampleTicks.set(ticks);
            ServerConfig.defaultFriendlyFire.set(friendlyFire);
            ServerConfig.SPEC.save();
        }
    }

    private final Screen parent;
    private final PartyListHudLayer hud;
    private final HudDraft draft = new HudDraft();
    private Rules rules;
    private boolean server;
    private final OptionListBox options = new OptionListBox();
    private final HeaderBox header = new HeaderBox();
    private final FooterBox footer = new FooterBox();
    private final List<UiBox> boxes = List.of(header, options, footer);

    public PartyConfigScreen(Screen parent, ClientPartyCache cache) {
        super(text("title"));
        this.parent = parent;
        hud = new PartyListHudLayer(cache);
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("rps.configuration." + key, args);
    }

    private boolean editable() {
        return minecraft.hasSingleplayerServer() && ServerConfig.SPEC.isLoaded();
    }

    private boolean inWorld() {
        return minecraft.player != null && minecraft.level != null;
    }

    protected void init() {
        if (editable() && rules == null) {
            rules = new Rules();
        }
        int column = Math.min(350, width - 20);
        int left = (width - column) / 2;
        options.build();
        header.place(left, 0, column);
        int start = header.height() + 5;
        if (options.rows.isEmpty()) {
            start += (height - FOOTER - start - options.height()) / 2;
        }
        options.place(left, start, column);
        footer.place(left, height - footer.height(), column);
    }

    public void renderBackground(GuiGraphics g, int mx, int my, float tick) {
        background(g, mx, my, tick, header.height());
        boxes.forEach(box -> box.draw(g));
    }

    public void onClose() {
        minecraft.setScreen(parent);
    }

    private Button button(int x, int y, int size, Component label, Runnable action) {
        return addRenderableWidget(
                Button.builder(label, b -> action.run()).bounds(x, y, size, 20).build());
    }

    private void select(boolean page) {
        if (server != page) {
            server = page;
            options.offset = 0;
            rebuildWidgets();
        }
    }

    private abstract class Dock implements UiBox {
        int x, y, width;

        public void place(int x, int y, int width) {
            this.x = x;
            this.y = y;
            this.width = width;
            controls();
        }

        abstract void controls();
    }

    /**
     * 沿用原版 TabButton 的四种精灵。页签复用本页的滚动区和两份草稿。
     */
    private final class PageTab extends Button {
        private final boolean selected;

        PageTab(int x, boolean page) {
            super(
                    x,
                    22,
                    114,
                    24,
                    text(page ? "rules" : "client"),
                    b -> PartyConfigScreen.this.select(page),
                    DEFAULT_NARRATION);
            selected = server == page;
        }

        protected void renderWidget(GuiGraphics g, int mx, int my, float tick) {
            String sprite =
                    "widget/tab"
                            + (selected ? "_selected" : "")
                            + (isHoveredOrFocused() ? "_highlighted" : "");
            RenderSystem.enableBlend();
            g.blitSprite(
                    ResourceLocation.withDefaultNamespace(sprite),
                    getX(),
                    getY(),
                    getWidth(),
                    getHeight());
            RenderSystem.disableBlend();
            int center = getX() + getWidth() / 2;
            g.drawCenteredString(
                    font, getMessage(), center, getY() + (selected ? 6 : 9), 0xffffffff);
            if (selected) {
                int half = font.width(getMessage()) / 2;
                g.fill(center - half, getY() + 17, center + half, getY() + 18, 0xffffffff);
            }
        }
    }

    private final class HeaderBox extends Dock {
        public int height() {
            return 46;
        }

        void controls() {
            addRenderableWidget(new PageTab(x + width / 2 - 114, false));
            addRenderableWidget(new PageTab(x + width / 2, true));
        }

        public void draw(GuiGraphics g) {
            g.drawCenteredString(font, title, x + width / 2, 7, 0xffffffff);
        }
    }

    /**
     * 原版滑块保留连续的鼠标和键盘位置，只将离散步长写回草稿。
     * 存档中超出界面范围的旧值在实际操作前原样保留。
     */
    private static final class NumericSlider extends AbstractSliderButton {
        private final int min, max, step;
        private final String suffix;
        private final IntConsumer change;
        private int current;

        NumericSlider(
                int x,
                int y,
                int initial,
                int min,
                int max,
                int step,
                String suffix,
                IntConsumer change) {
            super(
                    x,
                    y,
                    108,
                    20,
                    Component.literal(initial + suffix),
                    Math.clamp((initial - min) / (double) (max - min), 0, 1));
            this.min = min;
            this.max = max;
            this.step = step;
            this.suffix = suffix;
            this.change = change;
            current = initial;
        }

        protected void updateMessage() {
            setMessage(Component.literal(current + suffix));
        }

        protected void applyValue() {
            current = min + (int) Math.round(value * (max - min) / step) * step;
            change.accept(current);
        }
    }

    private static final int ROW = 29, SECTION = 12;

    private record Option(
            String key, String section, Supplier<Component> description, IntConsumer control) {
        int height() {
            return ROW + (section.isEmpty() ? 0 : SECTION);
        }
    }

    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        if (mx < options.x
                || mx >= options.x + options.width
                || my < options.y
                || my >= options.y + options.height()) {
            return false;
        }
        int next = Math.clamp(options.offset - (int) Math.signum(dy), 0, options.last);
        if (next == options.offset) {
            return false;
        }
        options.offset = next;
        rebuildWidgets();
        return true;
    }

    /**
     * 小节标题与首项一起滚动。按完整卡片测量可见区，末页从底部反推起点，避免出现半截控件。
     */
    private final class OptionListBox extends Dock {
        final List<Option> rows = new ArrayList<>();
        int offset, last, end, space;

        public int height() {
            return space;
        }

        void toggle(String key, String section, boolean state, Runnable change) {
            rows.add(
                    new Option(
                            key,
                            section,
                            () -> text(key + ".desc"),
                            line ->
                                    button(
                                            x + width - 67,
                                            line,
                                            61,
                                            text(state ? "on" : "off")
                                                    .copy()
                                                    .withColor(state ? 0xff62e6ac : 0xff9ca5b3),
                                            () -> {
                                                change.run();
                                                rebuildWidgets();
                                            })));
        }

        void number(
                String key, int value, int min, int max, int step, String suffix, IntConsumer set) {
            rows.add(
                    new Option(
                            key,
                            "",
                            () -> text(key + ".desc"),
                            line ->
                                    addRenderableWidget(
                                            new NumericSlider(
                                                    x + width - 114,
                                                    line,
                                                    value,
                                                    min,
                                                    max,
                                                    step,
                                                    suffix,
                                                    set))));
        }

        void friendlyFireButton(int line) {
            var label =
                    text(rules.friendlyFire ? "allow" : "forbid")
                            .copy()
                            .withColor(rules.friendlyFire ? 0xffff9a76 : 0xff62e6ac);
            button(
                    x + width - 67,
                    line,
                    61,
                    label,
                    () -> {
                        rules.friendlyFire = !rules.friendlyFire;
                        rebuildWidgets();
                    });
        }

        void layoutButton(int line) {
            button(
                                    x + width - 114,
                                    line,
                                    108,
                                    text("open"),
                                    () ->
                                            minecraft.setScreen(
                                                    new HudLayoutScreen(
                                                            PartyConfigScreen.this, hud, draft)))
                            .active =
                    inWorld();
        }

        void build() {
            rows.clear();
            if (!server) {
                toggle(
                        "hudEnabled",
                        "display",
                        draft.enabled,
                        () -> draft.enabled = !draft.enabled);
                toggle("showSelf", "", draft.self, () -> draft.self = !draft.self);
                toggle("selfFirst", "", draft.first, () -> draft.first = !draft.first);
                toggle("showOffline", "", draft.offline, () -> draft.offline = !draft.offline);
                toggle("showAvatar", "", draft.avatar, () -> draft.avatar = !draft.avatar);
                toggle("showHunger", "", draft.hunger, () -> draft.hunger = !draft.hunger);
                toggle("showArmor", "", draft.armor, () -> draft.armor = !draft.armor);
                rows.add(
                        new Option(
                                "effectMode",
                                "",
                                () -> text("effectMode.desc"),
                                line ->
                                        button(
                                                x + width - 96,
                                                line,
                                                90,
                                                text(
                                                        "effectMode."
                                                                + draft.mode
                                                                        .name()
                                                                        .toLowerCase(Locale.ROOT)),
                                                () -> {
                                                    var modes = ClientConfig.EffectMode.values();
                                                    draft.mode =
                                                            modes[
                                                                    (draft.mode.ordinal() + 1)
                                                                            % modes.length];
                                                    rebuildWidgets();
                                                })));
                Supplier<Component> summary =
                        () ->
                                inWorld()
                                        ? text(
                                                "summary",
                                                Math.round(draft.x * 100),
                                                Math.round(draft.y * 100),
                                                Math.round(draft.scale * 100))
                                        : text("world");
                rows.add(new Option("layout", "position", summary, this::layoutButton));
                number(
                        "scale",
                        (int) Math.round(draft.scale * 100),
                        50,
                        150,
                        5,
                        "%",
                        v -> draft.scale = v / 100.0);
            } else if (editable()) {
                number("maxMembers", rules.members, 2, 16, 1, "", v -> rules.members = v);
                number("inviteSeconds", rules.seconds, 15, 300, 15, " s", v -> rules.seconds = v);
                toggle("memberInvites", "", rules.invites, () -> rules.invites = !rules.invites);
                rows.add(
                        new Option(
                                "defaultFriendlyFire",
                                "",
                                () -> text("defaultFriendlyFire.desc"),
                                this::friendlyFireButton));
                number("sampleTicks", rules.ticks, 1, 20, 1, " t", v -> rules.ticks = v);
            }
            space =
                    Math.min(
                            PartyConfigScreen.this.height - header.height() - FOOTER - 10,
                            rows.isEmpty() ? 112 : rows.stream().mapToInt(Option::height).sum());
            last = rows.size();
            int room = space;
            while (last > 0 && room >= rows.get(last - 1).height()) {
                room -= rows.get(--last).height();
            }
            offset = Math.min(offset, last);
            end = offset;
            room = space;
            while (end < rows.size() && room >= rows.get(end).height()) {
                room -= rows.get(end++).height();
            }
        }

        void controls() {
            int bottom = y;
            for (int i = offset; i < end; i++) {
                var row = rows.get(i);
                bottom += row.height();
                row.control.accept(bottom - 25);
            }
        }

        public void draw(GuiGraphics g) {
            if (rows.isEmpty()) {
                g.fill(x, y, x + width, y + space, 0x38000000);
                g.drawCenteredString(font, text("bound"), x + width / 2, y + 26, 0xffffffff);
                g.drawCenteredString(font, text("local"), x + width / 2, y + 46, 0xffedf1fa);
                g.drawCenteredString(font, text("remote"), x + width / 2, y + 61, 0xffbbc4d2);
                g.drawCenteredString(
                        font, "config/rps-server.toml", x + width / 2, y + 78, 0xffeeeeee);
                return;
            }
            int line = y;
            for (int i = offset; i < end; i++) {
                var row = rows.get(i);
                if (!row.section.isEmpty()) {
                    g.drawString(font, text(row.section), x + 3, line + 1, 0xffffffff);
                    line += SECTION;
                }
                card(g, x, line, width, 28);
                g.drawString(font, text(row.key), x + 7, line + 4, 0xffffffff);
                g.drawString(font, row.description.get(), x + 7, line + 16, 0xffc2c2c2);
                line += ROW;
            }
            if (last > 0) {
                g.fill(
                        x + width + 2,
                        y + space * offset / rows.size(),
                        x + width + 4,
                        y + space * end / rows.size(),
                        0xffffffff);
            }
        }
    }

    private final class FooterBox extends Dock {
        public int height() {
            return FOOTER;
        }

        void controls() {
            if (!server || editable()) {
                button(
                        x + width / 2 - 139,
                        y + 9,
                        90,
                        text("defaults"),
                        () -> {
                            if (server) {
                                rules.reset();
                            } else {
                                draft.reset();
                            }
                            rebuildWidgets();
                        });
            }
            button(
                    x + width / 2 + (server && !editable() ? -92 : -45),
                    y + 9,
                    90,
                    Component.translatable("gui.cancel"),
                    PartyConfigScreen.this::onClose);
            button(
                    x + width / 2 + (server && !editable() ? 2 : 49),
                    y + 9,
                    90,
                    Component.translatable("rps.save"),
                    () -> {
                        draft.save();
                        if (editable()) {
                            rules.save();
                        }
                        onClose();
                    });
        }

        public void draw(GuiGraphics g) {}
    }
}
