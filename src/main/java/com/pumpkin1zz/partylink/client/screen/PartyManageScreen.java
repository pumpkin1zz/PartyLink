package com.pumpkin1zz.partylink.client.screen;

import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.input.MouseButtonEvent;
import com.mojang.authlib.GameProfile;
import com.pumpkin1zz.partylink.client.hud.*;
import com.pumpkin1zz.partylink.client.state.ClientPartyCache;
import com.pumpkin1zz.partylink.config.ClientConfig;
import com.pumpkin1zz.partylink.network.c2s.*;
import com.pumpkin1zz.partylink.network.dto.InviteDto;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.*;

/**
 * 自上而下停靠标题、待决邀请、队员、候选人、操作栏。只有内容和可见范围变化时才重建控件。
 */
public final class PartyManageScreen extends PartyScreen {
    private final ClientPartyCache cache;
    private final PartyListHudLayer hud;
    private final HeaderBox header = new HeaderBox();
    private final PendingBox pending = new PendingBox();
    private final List<PartyRuleToggle> rules;
    private final RuleBox ruleBox = new RuleBox();
    private final MemberListBox list = new MemberListBox();
    private final InviteBox invite = new InviteBox();
    private final FooterBox footer = new FooterBox();
    private final List<UiBox> boxes = List.of(header, pending, ruleBox, list, invite, footer);
    private List<PartyRowRenderer> rows;
    private List<GameProfile> candidates, filtered;
    private List<InviteDto> invites;
    private int revision;
    private boolean leader, confirm, feedbackVisible;
    private String query = "";
    private EditBox search;

    public PartyManageScreen(ClientPartyCache cache, List<PartyRuleToggle> rules) {
        super(text("title"));
        this.cache = cache;
        this.rules = List.copyOf(rules);
        hud = new PartyListHudLayer(cache);
    }

    private static Component text(String key) {
        return Component.translatable("rps." + key);
    }

    private void button(int x, int y, int w, String key, Runnable action) {
        addRenderableWidget(
                Button.builder(text(key), b -> action.run()).bounds(x, y, w, 18).build());
    }

    private List<GameProfile> candidates() {
        if (!rows.isEmpty() && !leader && !cache.memberInvites()) {
            return List.of();
        }
        var excluded = new HashSet<UUID>();
        excluded.add(minecraft.player.getUUID());
        rows.forEach(r -> excluded.add(r.member().playerId()));
        return minecraft.getConnection().getOnlinePlayers().stream()
                .map(i -> i.getProfile())
                .filter(p -> !excluded.contains(p.id()))
                .sorted(Comparator.comparing(GameProfile::name))
                .toList();
    }

    /**
     * 优先为每个非空区保留一行。剩余空间先容纳邀请候选，再扩展队员列表，超出区域分别滚动。
     */
    protected void init() {
        revision = cache.revision();
        feedbackVisible = (cache.feedbackColor() >>> 24) > 3;
        rows = hud.playerRows(true, ClientConfig.selfFirst.get(), true);
        leader = rows.stream().anyMatch(r -> r.self() && r.leader());
        confirm &= leader;
        invites = cache.invites();
        candidates = candidates();
        filtered =
                candidates.stream()
                        .filter(
                                p ->
                                        p.name()
                                                .toLowerCase(Locale.ROOT)
                                                .contains(query.toLowerCase(Locale.ROOT)))
                        .toList();
        int column = Math.min(350, width - 20);
        int budget = height - 48 - ruleBox.height() - FOOTER - (candidates.isEmpty() ? 0 : 24);
        int minList = rows.isEmpty() ? 58 : 36;
        pending.fit(invites.size(), Math.min(2, Math.max(1, (budget - minList - 23) / 24)));
        budget -= pending.height();
        invite.fit(filtered.size(), Math.min(3, Math.max(1, (budget - minList) / 23)));
        list.fit(rows.size(), Math.max(1, (budget - invite.visible * 23) / 36));
        int x = (width - column) / 2;
        header.place(x, 10, column);
        int y = 46;
        if (rows.isEmpty() && invites.isEmpty() && candidates.isEmpty()) {
            y = (height - list.height()) / 2;
        }
        for (var box : List.of(pending, ruleBox, list, invite)) {
            if (box.height() > 0) {
                box.place(x, y, column);
                y += box.height();
            }
        }
        if (footer.height() > 0) {
            footer.place(x, height - FOOTER + 2, column);
        }
    }

    private void refresh() {
        boolean focus = search != null && search.isFocused();
        search = null;
        rebuildWidgets();
        if (focus && search != null) {
            setFocused(search);
        }
    }

    public void tick() {
        if (search != null && !query.equals(search.getValue())) {
            query = search.getValue();
            invite.offset = 0;
            refresh();
        } else if ((rows.isEmpty() && feedbackVisible != ((cache.feedbackColor() >>> 24) > 3))
                || !invites.equals(cache.invites())
                || !candidates.equals(candidates())) {
            refresh();
        }
    }

    public boolean isPauseScreen() {
        return false;
    }

    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        for (var box : List.of(pending, list, invite)) {
            if (box.scroll(mx, my, (int) Math.signum(dy))) {
                refresh();
                return true;
            }
        }
        return false;
    }

    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        int button = event.button();
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (button == 0 && invite.contains(mx, my) && my >= invite.y + 24) {
            invite.send((int) (my - invite.y - 24) / 23 + invite.offset);
            return true;
        }
        return false;
    }

    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float tick) {
        if (revision != cache.revision() || ruleBox.changed()) {
            refresh();
        } else {
            rows = hud.playerRows(true, ClientConfig.selfFirst.get(), true);
        }
        background(g, mx, my, tick, 38);
        for (var box : boxes) {
            if (box.height() > 0) {
                box.draw(g);
            }
        }
    }

    private abstract class Dock implements UiBox {
        int x, y, w;

        public final void place(int left, int top, int width) {
            x = left;
            y = top;
            w = width;
            controls();
        }

        abstract void controls();

        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + height();
        }

        void stripe(GuiGraphicsExtractor g, int line, int h) {
            card(g, x, line, w, h);
        }
    }

    private abstract class ScrollBox extends Dock {
        int visible, offset, total;

        void fit(int count, int limit) {
            total = count;
            visible = Math.min(count, limit);
            offset = Math.clamp(offset, 0, count - visible);
        }

        boolean scroll(double mx, double my, int step) {
            if (!contains(mx, my) || visible == total) {
                return false;
            }
            int next = Math.clamp(offset - step, 0, total - visible);
            if (offset == next) {
                return false;
            }
            offset = next;
            return true;
        }

        void thumb(GuiGraphicsExtractor g) {
            if (visible < total) {
                g.fill(
                        x + w + 2,
                        y + height() * offset / total,
                        x + w + 4,
                        y + height() * (offset + visible) / total,
                        0xffcccccc);
            }
        }
    }

    private final class HeaderBox extends Dock {
        public int height() {
            return 28;
        }

        void controls() {
            button(
                    x + w - 120,
                    y,
                    49,
                    "settings",
                    () ->
                            minecraft.setScreen(
                                    new PartyConfigScreen(PartyManageScreen.this, cache)));
            button(
                    x + w - 67,
                    y,
                    67,
                    "layout",
                    () -> minecraft.setScreen(new HudLayoutScreen(PartyManageScreen.this, hud)));
        }

        public void draw(GuiGraphicsExtractor g) {
            g.text(font, title, x + 3, y + 5, 0xffffffff);
            if (!rows.isEmpty()) {
                int cx = x + font.width(title) + 31;
                g.fill(cx - 21, y + 2, cx + 21, y + 16, 0x58000000);
                g.centeredText(
                        font, rows.size() + " / " + cache.capacity(), cx, y + 5, 0xffeee6d6);
            }
        }
    }

    private final class PendingBox extends ScrollBox {
        public int height() {
            return visible * 24;
        }

        void controls() {
            for (int i = 0; i < visible; i++) {
                var id = invites.get(i + offset).id().value();
                int line = y + i * 24 + 2;
                button(
                        x + w - 110,
                        line,
                        51,
                        "accept",
                        () -> ClientPacketDistributor.sendToServer(new RespondInviteC2S(id, true)));
                button(
                        x + w - 55,
                        line,
                        51,
                        "decline",
                        () -> ClientPacketDistributor.sendToServer(new RespondInviteC2S(id, false)));
            }
        }

        public void draw(GuiGraphicsExtractor g) {
            for (int i = 0; i < visible; i++) {
                var entry = invites.get(i + offset);
                int line = y + i * 24;
                stripe(g, line, 22);
                g.fill(x, line, x + 2, line + 22, 0xffcccccc);
                g.text(
                        font,
                        entry.leader()
                                + "  ·  "
                                + Math.max(0, (cache.remaining(entry) + 999) / 1000)
                                + "s",
                        x + 8,
                        line + 7,
                        0xffffffff);
            }
            thumb(g);
        }
    }

    private final class RuleBox extends Dock {
        private final List<Integer> revisions = new ArrayList<>();

        public int height() {
            return rows.isEmpty() ? 0 : rules.size() * 26;
        }

        boolean changed() {
            if (height() == 0) {
                return false;
            }
            for (int i = 0; i < rules.size(); i++) {
                if (revisions.get(i) != rules.get(i).revision()) {
                    return true;
                }
            }
            return false;
        }

        void controls() {
            revisions.clear();
            int line = y;
            for (var rule : rules) {
                revisions.add(rule.revision());
                var label = rule.buttonText().copy().withColor(rule.buttonColor());
                addRenderableWidget(
                                        Button.builder(label, b -> rule.toggle())
                                                .bounds(x + w - 80, line + 3, 76, 18)
                                                .build())
                                .active =
                        leader;
                line += 26;
            }
        }

        public void draw(GuiGraphicsExtractor g) {
            int line = y;
            for (var rule : rules) {
                stripe(g, line, 24);
                g.text(font, rule.label(), x + 7, line + 8, 0xffffffff);
                line += 26;
            }
        }
    }

    private final class MemberListBox extends ScrollBox {
        public int height() {
            return rows.isEmpty() ? 58 : visible * 36;
        }

        void controls() {
            if (rows.isEmpty()) {
                button(
                        x + w / 2 - 56,
                        y + 34,
                        112,
                        "create",
                        () -> ClientPacketDistributor.sendToServer(new CreatePartyC2S()));
            }
            for (int i = 0; i < visible; i++) {
                var row = rows.get(i + offset);
                if (!leader || row.self()) {
                    continue;
                }
                var id = row.member().playerId();
                int line = y + i * 36 + 8;
                button(
                        x + w - 120,
                        line,
                        68,
                        "promote",
                        () -> ClientPacketDistributor.sendToServer(new TransferLeaderC2S(id)));
                button(
                        x + w - 48,
                        line,
                        44,
                        "kick",
                        () -> ClientPacketDistributor.sendToServer(new KickMemberC2S(id)));
            }
        }

        public void draw(GuiGraphicsExtractor g) {
            if (rows.isEmpty()) {
                g.blitSprite(RenderPipelines.GUI_TEXTURED, PartyRowRenderer.CROWN, x + w / 2 - 8, y + 1, 16, 13);
                g.centeredText(font, text("empty"), x + w / 2, y + 19, 0xffdddfe6);
            }
            for (int i = 0; i < visible; i++) {
                int line = y + i * 36;
                var r = rows.get(i + offset);
                stripe(g, line, 33);
                r.portrait(g, x + 7, line + 8, 16);
                if (r.leader()) {
                    g.blitSprite(RenderPipelines.GUI_TEXTURED, PartyRowRenderer.CROWN, x + 30, line + 5, 9, 7);
                }
                g.text(
                        font,
                        r.member().lastKnownName(),
                        x + 30 + (r.leader() ? 11 : 0),
                        line + 5,
                        r.row() == null ? 0xff999da9 : 0xfff4f1ea);
                r.summary(g, x + 30, line + 18, w - 34 - (leader && !r.self() ? 120 : 0));
            }
            thumb(g);
        }
    }

    private final class InviteBox extends ScrollBox {
        public int height() {
            return candidates.isEmpty() ? 0 : 24 + visible * 23;
        }

        void controls() {
            search =
                    addRenderableWidget(new EditBox(font, x + 1, y + 1, w - 2, 20, text("search")));
            search.setHint(text("search"));
            search.setValue(query);
            for (int i = 0; i < visible; i++) {
                int index = i + offset;
                button(x + w - 62, y + 25 + i * 23, 58, "invite", () -> send(index));
            }
        }

        void send(int index) {
            ClientPacketDistributor.sendToServer(new InvitePlayerC2S(filtered.get(index).id()));
        }

        public void draw(GuiGraphicsExtractor g) {
            for (int i = 0; i < visible; i++) {
                int line = y + 24 + i * 23;
                var p = filtered.get(i + offset);
                stripe(g, line, 21);
                PlayerFaceExtractor.extractRenderState(g, cache.skin(p.id()), x + 5, line + 3, 14);
                g.text(font, p.name(), x + 26, line + 7, 0xffeef2fa);
            }
            thumb(g);
        }
    }

    private final class FooterBox extends Dock {
        public int height() {
            return rows.isEmpty() && !feedbackVisible ? 0 : 28;
        }

        void controls() {
            if (rows.isEmpty()) {
                return;
            }
            if (confirm) {
                button(
                        x + w - 144,
                        y + 8,
                        68,
                        "back",
                        () -> {
                            confirm = false;
                            refresh();
                        });
                button(
                        x + w - 72,
                        y + 8,
                        72,
                        "confirm",
                        () -> ClientPacketDistributor.sendToServer(new DisbandPartyC2S()));
            } else {
                button(
                        x + w - 68,
                        y + 8,
                        68,
                        "leave",
                        () -> ClientPacketDistributor.sendToServer(new LeavePartyC2S()));
                if (leader) {
                    button(
                            x + w - 140,
                            y + 8,
                            68,
                            "disband",
                            () -> {
                                confirm = true;
                                refresh();
                            });
                }
            }
        }

        public void draw(GuiGraphicsExtractor g) {
            int color = cache.feedbackColor();
            if ((color >>> 24) > 3) {
                g.text(
                        font,
                        font.plainSubstrByWidth(cache.feedback().getString(), w - 150),
                        x + 2,
                        y + 13,
                        color);
            }
        }
    }
}
