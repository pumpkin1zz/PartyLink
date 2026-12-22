package com.pumpkin1zz.partylink.client.screen;

import com.mojang.logging.LogUtils;
import com.pumpkin1zz.partylink.api.PartyApi;
import com.pumpkin1zz.partylink.api.event.PartyEvents;
import com.pumpkin1zz.partylink.api.telemetry.*;
import com.pumpkin1zz.partylink.api.view.PartyView;
import com.pumpkin1zz.partylink.client.hud.PartyListHudLayer;
import com.pumpkin1zz.partylink.client.key.PartyKeyMappings;
import com.pumpkin1zz.partylink.client.state.ClientPartyCache;
import com.pumpkin1zz.partylink.config.ClientConfig;
import com.pumpkin1zz.partylink.config.ServerConfig;
import com.pumpkin1zz.partylink.server.storage.PartySavedData;

import net.minecraft.client.*;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.BooleanSupplier;

/**
 * 仅对 Gradle 复制的测试世界运行。按帧等待同步与界面稳定，服务端断言回到整合服线程执行。
 * 每轮对照同一个不可变队伍视图，避免重建队伍或旧客户端缓存掩盖存档错误。
 */
@Mod(value = "rps", dist = Dist.CLIENT)
public final class PartyClientTest {
    private record Step(String name, BooleanSupplier ready, Runnable action) {}

    private final Deque<Step> steps = new ArrayDeque<>();
    private final long started = System.nanoTime();
    private long since = started;
    private int stable;
    private boolean busy;
    private boolean info;
    private volatile boolean extensions, created, disbanded;
    private PartyView before;
    private Minecraft mc;
    private ClientPartyCache cache;

    public PartyClientTest(net.neoforged.fml.ModContainer container) {
        if (!"persistence".equals(System.getProperty("rps.clientTest"))) {
            return;
        }
        NeoForge.EVENT_BUS.register(this);
        PartyApi.registerResourceProvider(
                new MemberResourceProvider() {
                    public ResourceLocation id() {
                        return ResourceLocation.parse("rps:mana");
                    }

                    public int displayOrder() {
                        return 1;
                    }

                    public ResourceBarData sample(ServerPlayer player) {
                        return extensions ? new ResourceBarData(id(), 65, 100, 0x5e9eff, 1) : null;
                    }
                });
        PartyApi.registerBadgeProvider(
                new MemberBadgeProvider() {
                    public int priority() {
                        return 1;
                    }

                    public ResourceLocation resolveBadgeSprite(ServerPlayer player) {
                        return extensions
                                ? ResourceLocation.parse("minecraft:hud/heart/absorbing_full")
                                : null;
                    }
                });
        step(
                "主菜单工厂",
                this::title,
                () -> {
                    var factory =
                            container.getCustomExtension(IConfigScreenFactory.class).orElseThrow();
                    mc.setScreen(factory.createScreen(container, mc.screen));
                    check(mc.screen instanceof PartyConfigScreen, "配置工厂未注册");
                    scroll(-1);
                    check(!button("rps.configuration.open").active, "主菜单允许拖动");
                    scroll(1);
                    mc.screen.resize(mc, 320, 240);
                    check(mc.screen.mouseScrolled(160, 120, 0, -1), "小窗口无法滚动");
                    check(mc.screen.mouseScrolled(160, 120, 0, 1), "无法滚回顶部");
                    check(!mc.screen.mouseScrolled(160, 120, 0, 1), "到顶仍消费滚轮");
                    mc.screen.resize(
                            mc,
                            mc.getWindow().getGuiScaledWidth(),
                            mc.getWindow().getGuiScaledHeight());
                    click("rps.configuration.rules");
                });
        step(
                "主菜单只读",
                () -> mc.screen instanceof PartyConfigScreen,
                () -> {
                    click("gui.cancel");
                });
        step(
                "首次进档",
                this::title,
                () -> {
                    check(!ClientConfig.showSelf.getDefault(), "默认应隐藏自己");
                    ClientConfig.showSelf.set(false);
                    ClientConfig.showOffline.set(ClientConfig.showOffline.getDefault());
                    ClientConfig.showAvatar.set(ClientConfig.showAvatar.getDefault());
                    ClientConfig.effectMode.set(ClientConfig.effectMode.getDefault());
                    ClientConfig.showArmor.set(true);
                    ClientConfig.showHunger.set(true);
                    ClientConfig.selfFirst.set(true);
                    ClientConfig.hudEnabled.set(true);
                    ClientConfig.x.set(ClientConfig.x.getDefault());
                    ClientConfig.y.set(ClientConfig.y.getDefault());
                    ClientConfig.scale.set(ClientConfig.scale.getDefault());
                    open();
                });
        step(
                "准备场景",
                this::playing,
                () -> {
                    mc.options.pauseOnLostFocus = false;
                    if (serverView().isEmpty()) {
                        command("party create");
                    }
                    command("item replace entity @s armor.head with iron_helmet");
                    command("item replace entity @s armor.chest with iron_chestplate");
                    command("item replace entity @s armor.legs with iron_leggings");
                    command("item replace entity @s armor.feet with iron_boots");
                    command("time set day");
                    command("weather clear");
                    command("effect clear @s");
                    command("effect give @s speed 300");
                    command("effect give @s weakness 55");
                    command("effect give @s absorption 240 1");
                });
        step(
                "获取投影",
                () -> mc.player.getArmorValue() == 15 && mc.player.getAbsorptionAmount() > 0,
                () -> {
                    before = serverView().orElseThrow();
                    mc.getToasts().clear();
                    mc.gui.getChat().clearMessages(false);
                    KeyMapping.click(PartyKeyMappings.OPEN.getKey());
                });
        step(
                "单人隐藏",
                () -> mc.screen instanceof PartyManageScreen,
                () -> {
                    cache = screenCache();
                    checkProjection();
                    var layer = new PartyListHudLayer(cache);
                    check(
                            layer.rows(ClientConfig.showSelf.get(), true, true).isEmpty(),
                            "默认单人 HUD 应无可见行");
                    check(layer.rows(true, true, true).size() == 1, "管理页必须保留自己");
                    check(cache.rows().get(mc.player.getUUID()).data().armor() == 15, "铁甲遥测错误");
                    click("rps.layout");
                    check(mc.screen instanceof HudLayoutScreen, "管理页布局未打开");
                    click("rps.reset");
                    click("rps.save");
                    check(
                            mc.screen instanceof PartyManageScreen && !ClientConfig.showSelf.get(),
                            "直达排版修改了显示开关");
                    click("rps.settings");
                    click("rps.configuration.off");
                    click("gui.cancel");
                    check(!ClientConfig.showSelf.get(), "取消后草稿泄漏");
                    click("rps.settings");
                });
        step(
                "界面配置",
                () -> mc.screen instanceof PartyConfigScreen,
                () -> {
                    shot("01_config_hud_tab");
                    click("rps.configuration.off");
                    scroll(-1);
                    check(button("rps.configuration.open").active, "世界内布局不可用");
                    slide(.75, "125%");
                    slide(.5, "100%");
                    click("rps.configuration.open");
                });
        step(
                "切换五人示例",
                () -> mc.screen instanceof HudLayoutScreen,
                () -> {
                    click("rps.preview");
                });
        step(
                "拖动",
                () -> mc.screen instanceof HudLayoutScreen,
                () -> {
                    var screen = mc.screen;
                    check(screen.mouseClicked(24, 48, 0), "未选中示例");
                    screen.mouseDragged(58, 50, 0, 34, 2);
                    screen.mouseScrolled(58, 50, 0, 1);
                });
        step(
                "完整预览",
                () -> mc.screen instanceof HudLayoutScreen,
                () -> {
                    shot("02_hud_effects_tiers");
                    mc.screen.mouseReleased(58, 50, 0);
                    click("rps.save");
                });
        step(
                "页签草稿",
                () -> mc.screen instanceof PartyConfigScreen,
                () -> {
                    check(
                            !ClientConfig.showSelf.get() && ClientConfig.scale.get() == 1.0,
                            "提前写入配置");
                    scroll(1);
                    click("rps.configuration.on", 4);
                    click("rps.configuration.on", 3);
                    click("rps.configuration.effectMode.all");
                    scroll(-1);
                    click("rps.configuration.open");
                    click("rps.preview");
                });
        step(
                "隐藏离线成员与头像",
                () -> mc.screen instanceof HudLayoutScreen,
                () -> {
                    shot("03_hud_toggles_off");
                    click("gui.cancel");
                    scroll(1);
                    click("rps.configuration.off");
                    click("rps.configuration.off");
                    click("rps.configuration.effectMode.harmful_only");
                    click("rps.configuration.effectMode.off");
                    click("rps.configuration.rules");
                    click("rps.configuration.defaults");
                    slide(.5, "9");
                });
        step(
                "规则保存",
                () -> mc.screen instanceof PartyConfigScreen,
                () -> {
                    click("rps.save");
                    check(
                            ServerConfig.maxMembers.get() == 9 && ClientConfig.showSelf.get(),
                            "两页保存失败");
                });
        step(
                "退出",
                () -> mc.screen instanceof PartyManageScreen,
                () -> {
                    check(
                            ClientConfig.scale.get() == 1.05 && ClientConfig.x.get() > 0.025,
                            "排版未保存");
                    mc.screen.onClose();
                    leave();
                });
        step(
                "断线清理",
                this::title,
                () -> {
                    check(
                            cache.party().isEmpty()
                                    && cache.rows().isEmpty()
                                    && cache.invites().isEmpty(),
                            "缓存未清空");
                    extensions = true;
                    open();
                });
        step(
                "重进",
                this::playing,
                () -> {
                    check(ServerConfig.maxMembers.get() == 9, "规则未恢复");
                    check(
                            ClientConfig.showAvatar.get()
                                    && ClientConfig.showOffline.get()
                                    && ClientConfig.effectMode.get() == ClientConfig.EffectMode.ALL,
                            "显示选项未恢复");
                    check(before.equals(serverView().orElseThrow()), "队伍未恢复");
                    checkProjection();
                    check(
                            ClientConfig.showSelf.get()
                                    && ClientConfig.scale.get() == 1.05
                                    && ClientConfig.x.get() > 0.025,
                            "布局未恢复");
                    command("attribute @s minecraft:generic.max_health base set 53");
                    command("effect give @s instant_health 1 4 true");
                    command("effect give @s absorption 180 5 true");
                });
        step(
                "三层生命与双层吸收",
                () -> {
                    var data = cache.rows().get(mc.player.getUUID()).data();
                    return data.hp() == 53 && data.shield() == 24;
                },
                this::requestInfo);
        step(
                "重进与扩展",
                () -> info && cache.rows().get(mc.player.getUUID()).data().badge().isPresent(),
                () -> {
                    check(
                            cache.rows().get(mc.player.getUUID()).data().bars().size() == 1,
                            "资源条未同步");
                    shot("04_rejoin_and_default");
                    extensions = false;
                    command("party disband");
                });
        step(
                "解散",
                () -> disbanded && cache.party().isEmpty(),
                () -> {
                    mc.gui.getChat().clearMessages(false);
                    KeyMapping.click(PartyKeyMappings.OPEN.getKey());
                });
        step(
                "空态",
                () -> mc.screen instanceof PartyManageScreen,
                () -> {
                    click("rps.create");
                });
        step(
                "建队事件",
                () -> created && cache.party().isPresent(),
                () -> {
                    check(
                            !before.partyId().equals(serverView().orElseThrow().partyId()),
                            "新队伍沿用旧 ID");
                    leave();
                });
        step(
                "结束",
                this::title,
                () -> {
                    LogUtils.getLogger().info("PartyLink 验收通过");
                    mc.stop();
                });
    }

    @SubscribeEvent
    public void onCreated(PartyEvents.Created event) {
        created = PartyApi.getParty(event.server(), event.change().party().partyId()).isPresent();
    }

    @SubscribeEvent
    public void onDisbanded(PartyEvents.Disbanded event) {
        disbanded =
                PartyApi.getParty(event.server(), event.change().finalParty().partyId()).isEmpty();
    }

    @SubscribeEvent
    public void chat(ClientChatReceivedEvent.System event) {
        String message = event.getMessage().getString();
        if (message.contains("PartyLink")
                && message.contains(mc.player.getGameProfile().getName())) {
            info = true;
        }
    }

    private void step(String name, BooleanSupplier ready, Runnable action) {
        steps.add(new Step(name, ready, action));
    }

    private boolean title() {
        return mc.screen instanceof TitleScreen && mc.getOverlay() == null;
    }

    private boolean playing() {
        return mc.player != null && mc.screen == null && mc.getOverlay() == null;
    }

    private void open() {
        mc.options.pauseOnLostFocus = false;
        mc.createWorldOpenFlows()
                .openWorld(
                        "PartyVerification",
                        () -> {
                            throw new AssertionError("测试存档打开失败");
                        });
    }

    private void leave() {
        mc.level.disconnect();
        mc.disconnect();
        mc.setScreen(new TitleScreen());
    }

    private void command(String value) {
        mc.getConnection().sendCommand(value);
    }

    private void requestInfo() {
        info = false;
        mc.gui.getChat().clearMessages(false);
        command("party info");
    }

    private void slide(double fraction, String expected) {
        var slider =
                mc.screen.children().stream()
                        .filter(AbstractSliderButton.class::isInstance)
                        .map(AbstractSliderButton.class::cast)
                        .findFirst()
                        .orElseThrow();
        double x = slider.getX() + 4 + (slider.getWidth() - 8) * fraction;
        double y = slider.getY() + 10;
        check(mc.screen.mouseClicked(x, y, 0), "滑块未响应");
        mc.screen.mouseReleased(x, y, 0);
        check(slider.getMessage().getString().equals(expected), "滑块显示值不匹配 " + expected);
    }

    private void scroll(int direction) {
        var screen = mc.screen;
        for (int i = 0; i < 10; i++) {
            if (!screen.mouseScrolled(screen.width / 2, screen.height / 2, 0, direction)) {
                return;
            }
        }
        throw new AssertionError("滚轮未在列表边界停止");
    }

    private Button button(String key) {
        return button(key, 0);
    }

    private Button button(String key, int index) {
        return mc.screen.children().stream()
                .filter(Button.class::isInstance)
                .map(Button.class::cast)
                .filter(
                        b ->
                                b.getMessage().getContents() instanceof TranslatableContents label
                                        && label.getKey().equals(key))
                .skip(index)
                .findFirst()
                .orElseThrow();
    }

    private void click(String key) {
        click(key, 0);
    }

    private void click(String key, int index) {
        var button = button(key, index);
        check(mc.screen.mouseClicked(button.getX() + 5, button.getY() + 5, 0), "按钮未响应 " + key);
    }

    private ClientPartyCache screenCache() {
        try {
            var field = PartyManageScreen.class.getDeclaredField("cache");
            field.setAccessible(true);
            return (ClientPartyCache) field.get(mc.screen);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private void checkProjection() {
        check(PartyView.of(cache.party().orElseThrow()).equals(before), "客户端队伍投影不一致");
        check(cache.rows().containsKey(mc.player.getUUID()), "缺少在线遥测");
    }

    private Optional<PartyView> serverView() {
        var server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        return server.submit(
                        () -> {
                            var view = PartyApi.findParty(server, id);
                            var data =
                                    server.overworld()
                                            .getDataStorage()
                                            .computeIfAbsent(PartySavedData.FACTORY, "rps_parties");
                            check(
                                    view.equals(
                                            data.parties().stream()
                                                    .filter(
                                                            p ->
                                                                    p.members().stream()
                                                                            .anyMatch(
                                                                                    m ->
                                                                                            m.playerId()
                                                                                                    .equals(
                                                                                                            id)))
                                                    .findFirst()
                                                    .map(PartyView::of)),
                                    "存档与查询视图不一致");
                            return view;
                        })
                .orTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
                .join();
    }

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new AssertionError(message);
        }
    }

    private void shot(String name) {
        var dir = Path.of(System.getProperty("rps.screenshots"));
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Files.createDirectories(dir);
            image.writeToFile(dir.resolve(name + ".png"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @SubscribeEvent
    public void frame(RenderFrameEvent.Post event) {
        if (busy || steps.isEmpty()) {
            return;
        }
        mc = Minecraft.getInstance();
        var next = steps.getFirst();
        long now = System.nanoTime();
        if (now - since > 60_000_000_000L || now - started > 180_000_000_000L) {
            shot("failure");
            throw new AssertionError("超时 " + next.name() + " " + mc.screen);
        }
        if (!next.ready().getAsBoolean()) {
            stable = 0;
            return;
        }
        if (++stable < 8 || now - since < 1_000_000_000L) {
            return;
        }
        busy = true;
        LogUtils.getLogger().info("PartyLink 验收 {}", next.name());
        steps.removeFirst().action().run();
        since = System.nanoTime();
        stable = 0;
        busy = false;
    }
}
