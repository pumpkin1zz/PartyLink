package com.pumpkin1zz.partylink.clienttest;

import com.pumpkin1zz.partylink.server.storage.PartyStorage;
import com.pumpkin1zz.partylink.client.screen.*;

import net.minecraft.client.renderer.RenderPipelines;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import com.pumpkin1zz.partylink.api.PartyApi;
import com.pumpkin1zz.partylink.api.PartyColors;
import com.pumpkin1zz.partylink.api.client.*;
import com.pumpkin1zz.partylink.api.event.PartyEvents;
import com.pumpkin1zz.partylink.api.telemetry.*;
import com.pumpkin1zz.partylink.api.view.PartyView;
import com.pumpkin1zz.partylink.client.hud.PartyListHudLayer;
import com.pumpkin1zz.partylink.client.key.PartyKeyMappings;
import com.pumpkin1zz.partylink.client.state.ClientPartyCache;
import com.pumpkin1zz.partylink.config.ClientConfig;
import com.pumpkin1zz.partylink.config.ServerConfig;
import com.pumpkin1zz.partylink.core.PartyFailure;
import com.pumpkin1zz.partylink.core.model.*;
import com.pumpkin1zz.partylink.feature.friendlyfire.FriendlyFireRules;
import com.pumpkin1zz.partylink.feature.marker.*;
import com.pumpkin1zz.partylink.network.dto.TelemetryDto;
import com.pumpkin1zz.partylink.server.storage.PartySavedData;

import net.minecraft.util.Util;
import net.minecraft.client.*;
import net.minecraft.client.input.*;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsList;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import org.lwjgl.glfw.GLFW;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.BooleanSupplier;

/**
 * 仅对 Gradle 复制的测试世界运行。按帧等待同步与界面稳定，服务端断言回到整合服线程执行。
 * 每轮对照同一个不可变队伍视图，避免重建队伍或旧客户端缓存掩盖存档错误。
 */
@Mod(value = "rps_clienttest", dist = Dist.CLIENT)
public final class PartyClientTest {
    private record Step(String name, BooleanSupplier ready, Runnable action) {}

    private final Deque<Step> steps = new ArrayDeque<>();
    private final long started = System.nanoTime();
    private long since = started;
    private int stable;
    private boolean busy;
    private boolean info, queried;
    private final UUID partner = UUID.fromString("00000000-0000-4000-8000-00000020d0ff");
    private boolean seeded;
    private Wolf wolf;
    private PartyManageScreen management;

    /**
     * 只在隔离副本首次启动时预置旧版双人队。重进必须交给正式存档还原。
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void seed(ServerStartingEvent e) {
        if (seeded) {
            return;
        }
        seeded = true;
        var server = e.getServer();
        var profile = server.getSingleplayerProfile();
        var id = profile.id();
        var data = PartyStorage.open(server, PartySavedData.TYPE);
        var folder = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.DATA);
        var legacy = folder.resolve("rps_parties.dat");
        if (Files.exists(legacy) && !Files.exists(folder.resolve("rps/parties.dat"))) {
            try {
                var tag = server.getDataStorage().readTagFromDisk(legacy, null,
                        net.minecraft.SharedConstants.getCurrentVersion().dataVersion().version());
                var original = PartySavedData.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE,
                        tag.getCompound("data").orElseThrow()).getOrThrow();
                check(data.parties().equals(original.parties()), "旧队伍迁移前后不一致");
            } catch (IOException e1) {
                throw new UncheckedIOException(e1);
            }
        }
        data.replace(
                List.of(
                        new PartySnapshot(
                                new PartyId(UUID.randomUUID()),
                                id,
                                List.of(
                                        new PartyMemberRecord(id, profile.name(), 0),
                                        new PartyMemberRecord(partner, "Partner", 1)))));
    }

    private void onServer(java.util.function.Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        server.submit(() -> action.accept(server.getPlayerList().getPlayer(id)))
                .orTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
                .join();
    }

    /**
     * 同一只狼在前后两次攻击间只改变队内规则，排除无敌帧与虚弱造成的假阳性。
     */
    private void protectedCombat(ServerPlayer dev) {
        var level = dev.level();
        var rules = FriendlyFireRules.open(dev.level().getServer());
        var other = new FakePlayer(level, new GameProfile(partner, "Partner"));
        check(rules.setFriendlyFire(other, true).failure() == PartyFailure.NOT_LEADER, "非队长越权");
        check(!rules.allowed(before.partyId().value()), "旧队应默认保护");
        wolf = new Wolf(EntityType.WOLF, level);
        wolf.setOwner(other);
        wolf.setTame(true, true);
        wolf.setNoAi(true);
        wolf.snapTo(dev.getX() + 1, dev.getY(), dev.getZ());
        check(level.addFreshEntity(wolf), "生成驯服狼失败");
        float health = wolf.getHealth();
        dev.attack(wolf);
        check(wolf.getHealth() == health, "队友宠物受到近战伤害");
        var arrow =
                new Arrow(level, dev, Items.ARROW.getDefaultInstance(), null) {
                    void hit() {
                        setDeltaMovement(1, 0, 0);
                        onHitEntity(new EntityHitResult(wolf));
                    }
                };
        arrow.hit();
        arrow.discard();
        check(wolf.getHealth() == health, "队友宠物受到箭伤");
        dev.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        var hostile = EntityType.HUSK.create(level, EntitySpawnReason.COMMAND);
        wolf.setTarget(hostile);
        check(wolf.getTarget() == hostile, "原目标未设置");
        check(wolf.canAttack(dev), "原版已过滤队友目标");
        wolf.setTarget(dev);
        check(wolf.getTarget() == null, "宠物索敌未清空");
        var potion = new ThrownSplashPotion(level, dev, Items.SPLASH_POTION.getDefaultInstance());
        wolf.hurtServer(level, level.damageSources().indirectMagic(potion, dev), 4);
        potion.discard();
        check(wolf.getHealth() < health, "错误拦截喷溅药水");
        wolf.setHealth(health);
        wolf.invulnerableTime = 0;
    }

    private void verifyRule(boolean allowed) {
        onServer(
                dev ->
                        check(
                                FriendlyFireRules.open(dev.level().getServer()).allowed(before.partyId().value())
                                        == allowed,
                                "队内友伤规则不匹配"));
    }

    private volatile boolean extensions, created, disbanded;
    private PartyView before;
    private Minecraft mc;
    private ClientPartyCache cache;

    public PartyClientTest() {
        var container = net.neoforged.fml.ModList.get().getModContainerById("rps").orElseThrow();
        if (!"persistence".equals(System.getProperty("rps.clientTest"))) {
            return;
        }
        NeoForge.EVENT_BUS.register(this);
        PartyApi.registerResourceProvider(new Extra(Identifier.parse("rps:mana"), 1, 13, 0x5e9eff));
        PartyApi.registerSubUnitProvider(owner -> distantUnit == null ? List.of() : List.of(distantUnit));
        PartyApi.registerResourceBelow(PartyBarIds.HEALTH, new Extra(THIRST, 0, 13, 0x40afff));
        PartyApi.registerResourceProvider(new Extra(ENERGY, 2, 17, 0xffa536));
        PartyApi.registerResourceProvider(new Extra(FOCUS, 3, 9, 0x43e6ac));
        PartyClientApi.registerResourceRenderer(THIRST, ResourceBarRenderer.iconStrip(
                Identifier.parse("minecraft:hud/heart/container"),
                Identifier.parse("rps:heart_blue_half"), Identifier.parse("rps:heart_blue_full")));
        PartyApi.registerBadgeProvider(
                new MemberBadgeProvider() {
                    public int priority() {
                        return 1;
                    }

                    public Identifier resolveBadgeSprite(ServerPlayer player) {
                        return extensions
                                ? Identifier.parse("minecraft:hud/heart/absorbing_full")
                                : null;
                    }
                });
        step("打开原版按键设置", this::title, this::openKeyBinds);
        step(
                "按键分类",
                () -> mc.screen instanceof KeyBindsScreen,
                () -> {
                    shot("06_keybinds_category");
                    mc.screen.onClose();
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
                    mc.screen.resize(320, 240);
                    check(mc.screen.mouseScrolled(160, 120, 0, -1), "小窗口无法滚动");
                    check(mc.screen.mouseScrolled(160, 120, 0, 1), "无法滚回顶部");
                    check(!mc.screen.mouseScrolled(160, 120, 0, 1), "到顶仍消费滚轮");
                    mc.screen.resize(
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

                    command("effect give @s absorption 240 1");
                });
        step(
                "获取投影",
                () -> mc.player.getArmorValue() == 15 && mc.player.getAbsorptionAmount() > 0,
                () -> {
                    before = serverView().orElseThrow();
                    mc.getToastManager().clear();
                    mc.gui.getChat().clearMessages(false);
                    KeyMapping.click(manageKey.getKey());
                });
        step(
                "双人队过滤",
                () -> mc.screen instanceof PartyManageScreen,
                () -> {
                    cache = screenCache();
                    checkProjection();
                    var layer = new PartyListHudLayer(cache);
                    check(
                            layer.rows(ClientConfig.showSelf.get(), true, false).isEmpty(),
                            "默认单人 HUD 应无可见行");
                    check(layer.rows(true, true, true).size() == 2, "管理页必须保留自己");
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
                    shot("06b_config");
                    click("rps.configuration.off");
                    scroll(-1);
                    check(button("rps.configuration.open").active, "世界内布局不可用");
                    slide(.75, "125%");
                    slide(.5, "100%");
                    click("rps.configuration.open");
                });
        step(
                "切换六人示例",
                () -> mc.screen instanceof HudLayoutScreen,
                () -> {
                    click("rps.preview");
                });
        step(
                "拖动",
                () -> mc.screen instanceof HudLayoutScreen,
                () -> {
                    var screen = mc.screen;
                    check(screen.mouseClicked(mouse(24, 48), false), "未选中示例");
                    screen.mouseDragged(mouse(58, 50), 34, 2);
                    screen.mouseScrolled(58, 50, 0, 1);
                });
        step(
                "完整预览",
                () -> mc.screen instanceof HudLayoutScreen,
                () -> {
                    shot("02_hud_all_states_preview");
                    mc.screen.mouseReleased(mouse(58, 50));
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
                    scroll(-1);
                    click("rps.configuration.open");
                    click("rps.preview");
                });
        step(
                "无头像六人预览",
                () -> mc.screen instanceof HudLayoutScreen,
                () -> {
                    shot("03_hud_no_avatar_states");
                    click("gui.cancel");
                    scroll(1);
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
                    click("rps.configuration.forbid");
                    click("rps.configuration.allow");
                    click("rps.save");
                    check(
                            ServerConfig.maxMembers.get() == 9 && ClientConfig.showSelf.get(),
                            "两页保存失败");
                });
        step(
                "禁止友伤与药水豁免",
                () -> mc.screen instanceof PartyManageScreen,
                () -> {
                    onServer(this::protectedCombat);
                    click("rps.friendlyfire.off");
                });
        step(
                "允许友伤",
                () -> buttons("rps.friendlyfire.on").findAny().isPresent(),
                () -> {
                    check(cache.feedbackColor() == 0, "切换成功后不应显示底部反馈");
                    verifyRule(true);
                    check(button("rps.friendlyfire.on").active, "队长按钮未刷新");
                    onServer(
                            dev -> {
                                try {
                                    float health = wolf.getHealth();
                                    dev.attack(wolf);
                                    check(wolf.getHealth() < health, "允许友伤后狼未掉血");
                                } finally {
                                    wolf.discard();
                                    wolf = null;
                                }
                            });
                    management = (PartyManageScreen) mc.screen;
                    management.onClose();
                    command("gamerule immediate_respawn false");
                    command("gamerule natural_health_regeneration false");
                    command("gamerule keep_inventory true");
                    command("effect clear @s");
                });
        // 原版服务端在出生后的前 60 刻免疫普通伤害，等待生存模式和玩家状态同步。
        step(
                "生存模式受伤",
                () ->
                        playing()
                                && !mc.player.getAbilities().invulnerable
                                && mc.player.tickCount > 60
                                && mc.player.getAbsorptionAmount() == 0,
                () -> {
                    command("damage @s 16 minecraft:magic");
                });
        step(
                "危急遥测",
                () -> playing() && vitals().hp() == 4 && vitals().max() == 20 && vitals().alive(),
                () -> {
                    check(ClientConfig.showSelf.get(), "真实 HUD 未显示自己");
                    mc.gui.getChat().clearMessages(false);
                });
        step(
                "真实危急亮槽",
                () -> playing() && Util.getMillis() % 850 < 300,
                () -> {
                    check(vitals().hp() == 4 && vitals().alive(), "血量未保持危急状态");
                    shot("01_hud_critical_live");
                    command("kill @s");
                });
        step(
                "真实死亡遥测",
                () -> mc.screen instanceof DeathScreen && !vitals().alive(),
                () -> {
                    check(mc.player.isDeadOrDying() && vitals().hp() == 0, "死亡投影不一致");
                    mc.setScreen(management);
                });
        step(
                "等待复活与离线同框",
                () -> mc.screen == management,
                () -> {
                    check(
                            !vitals().alive() && cache.party().orElseThrow().members().size() == 2,
                            "缺少阵亡与离线成员");
                    shot("04_manage_and_respawn");
                    mc.setScreen(null);
                    mc.player.respawn();
                });
        step(
                "真实重生恢复",
                () -> playing() && vitals().alive() && vitals().hp() == vitals().max(),
                () -> {
                    check(mc.player.getHealth() == mc.player.getMaxHealth(), "重生后未满血");
                    mc.gui.getChat().clearMessages(false);
                });
        step(
                "恢复后 HUD",
                this::playing,
                () -> {
                    shot("05_respawn_recovered");
                    command("difficulty normal");
                    command("time set noon");
                    command("weather clear");
                    command("gamemode creative");
                    command("gamerule spawn_mobs false");
                });
        markerSteps();
        step(
                "清理标记场景",
                this::playing,
                () -> {
                    onServer(dev -> monsters.forEach(Mob::discard));
                    mc.setScreen(management);
                    command("party kick Partner");
                });
        step(
                "退出",
                () ->
                        mc.screen instanceof PartyManageScreen
                                && cache.party().orElseThrow().members().size() == 1,
                () -> {
                    before = serverView().orElseThrow();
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
                    command("attribute @s minecraft:max_health base set 53");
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
                            cache.rows().get(mc.player.getUUID()).data().bars().size() == 4,
                            "资源条未同步");
                    verifyRule(true);
                    command("party friendlyfire");
                });
        extensionSteps();
        step(
                "查询持久化规则",
                () -> queried,
                () -> {
                    command("party friendlyfire off");
                });
        step(
                "指令关闭",
                this::playing,
                () -> {
                    verifyRule(false);
                    command("party friendlyfire on");
                });
        step(
                "指令开启",
                this::playing,
                () -> {
                    verifyRule(true);
                    command("party friendlyfire off");
                });
        step(
                "恢复保护",
                this::playing,
                () -> {
                    verifyRule(false);
                    extensions = false;
                    onServer(
                            dev -> {
                                monsters.clear();
                                var mob = EntityType.HUSK.create(dev.level(), EntitySpawnReason.COMMAND);
                                mob.setNoAi(true);
                                mob.snapTo(dev.getX() + 2, dev.getY(), dev.getZ());
                                check(dev.level().addFreshEntity(mob), "解散靶生成失败");
                                monsters.add(mob);
                            });
                    tag(0, TargetMark.STAR);
                    var pos = mc.player.position();
                    ClientPacketDistributor.sendToServer(
                            new SendPingC2S(
                                    PingKind.LOCATION,
                                    Optional.empty(),
                                    -1,
                                    pos.x,
                                    pos.y,
                                    pos.z,
                                    BlockPos.containing(pos)));
                });
        step(
                "解散前标点",
                () -> !markers.pings().isEmpty() && tagged(0, TargetMark.STAR),
                () -> {
                    command("party disband");
                });
        step(
                "解散",
                () ->
                        disbanded
                                && cache.party().isEmpty()
                                && markers.pings().isEmpty()
                                && markers.marks().isEmpty(),
                () -> {
                    onServer(dev -> monsters.forEach(Mob::discard));
                    mc.gui.getChat().clearMessages(false);
                    KeyMapping.click(manageKey.getKey());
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
                    onServer(
                            dev -> {
                                var rules = FriendlyFireRules.open(dev.level().getServer());
                                check(
                                        rules.data().allowed(before.partyId().value(), true),
                                        "旧队规则未删除");
                                var id =
                                        PartyApi.findParty(dev.level().getServer(), dev.getUUID())
                                                .orElseThrow()
                                                .partyId()
                                                .value();
                                check(!rules.data().allowed(id, true), "建队未固定默认值");
                            });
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
        if (message.equals(
                net.minecraft.network.chat.Component.translatable("rps.friendlyfire.query.on")
                        .getString())) {
            queried = true;
        }
        if (message.contains("PartyLink")
                && message.contains(mc.player.getGameProfile().name())) {
            info = true;
        }
    }

    private SyncMarkersS2C markers = new SyncMarkersS2C(List.of(), List.of());
    private final List<Mob> monsters = new ArrayList<>();
    private KeyMapping manageKey, markerKey;

    @SubscribeEvent
    public void markers(MarkerModule.Received e) {
        markers = e.snapshot;
    }

    private void tag(int i, TargetMark mark) {
        ClientPacketDistributor.sendToServer(
                new SetTargetMarkC2S(Optional.of(mark), monsters.get(i).getId(), false));
    }

    private boolean tagged(int i, TargetMark mark) {
        return markers.marks().stream()
                .anyMatch(m -> m.mark() == mark && m.entityId() == monsters.get(i).getId());
    }

    private void partnerCommand(ServerPlayer dev, Mob target, String cmd) {
        var partnerPlayer = new FakePlayer(dev.level(), new GameProfile(partner, "Partner"));
        partnerPlayer.snapTo(target.getX(), target.getY(), target.getZ() - 6, 0, 6);
        var hit = LockedTarget.pick(partnerPlayer, 1);
        check(hit.entityId() == target.getId(), "队友射线未命中指定目标 " + hit);
        try {
            var dispatcher = dev.level().getServer().getCommands().getDispatcher();
            check(dispatcher.execute(cmd, partnerPlayer.createCommandSourceStack()) == 1,
                    "队友指令失败 " + cmd);
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new AssertionError(cmd, e);
        }
    }

    private void tap() {
        KeyMapping.click(markerKey.getKey());
    }

    private SyncMarkersS2C.PingDto ownPing() {
        return markers.pings().stream()
                .filter(p -> p.senderId().equals(mc.player.getUUID()))
                .findFirst()
                .orElseThrow();
    }

    /**
     * 在测试窗口模拟持续按住，不向系统桌面发送按键。拾取、扇区命中、提交及网络回包均走正式实现。
     */
    private void wheel(boolean entity) {
        var target = LockedTarget.pick(mc.player, 1);
        check((target.entityId() >= 0) == entity && target.point() != null, "轮盘拾取错误 " + target);
        wheelTarget = target;
        markerKey.setDown(true);
        tap();
    }

    private LockedTarget wheelTarget;

    /**
     * 由正式按键逻辑完成长按计时和锁定。仅替换窗口的物理按键读取，避免操作桌面。
     */
    @SubscribeEvent
    public void opening(ScreenEvent.Opening event) {
        if (event.getNewScreen() instanceof MarkerWheelScreen wheel) {
            check(wheel.getTitle().equals(wheelTarget.title()), "长按锁定目标发生变化");
            event.setNewScreen(
                    new MarkerWheelScreen(
                            wheelTarget, markerKey, () -> true, () -> cache.party().isPresent()));
        }
    }

    @SubscribeEvent
    public void hover(ScreenEvent.Init.Post event) {
        if (event.getScreen() instanceof MarkerWheelScreen wheel) {
            wheel.mouseMoved(wheel.width / 2, wheel.height / 2 - 63);
        }
    }

    private static final Identifier THIRST = Identifier.parse("test:thirst");
    private static final Identifier ENERGY = Identifier.parse("test:energy");
    private static final Identifier FOCUS = Identifier.parse("test:focus");
    private final UUID dataId = UUID.randomUUID();
    private Mob companion;
    private int points;
    private boolean sparkAlive = true;
    private double savedX, savedY, savedScale;
    private boolean flashCaptured;
    private SubUnitSnapshot distantUnit;
    private boolean customPortraitDrawn;

    private final class Extra implements MemberResourceProvider {
        private final Identifier id;
        private final int order, points, color;

        Extra(Identifier id, int order, int points, int color) {
            this.id = id;
            this.order = order;
            this.points = points;
            this.color = color;
        }

        public Identifier id() {
            return id;
        }
        public int displayOrder() {
            return order;
        }
        public ResourceBarData sample(ServerPlayer player) {
            return extensions ? new ResourceBarData(id, points, 20, color, order) : null;
        }
    }

    private void attachUnits(ServerPlayer owner) {
        var level = owner.level();
        companion = EntityType.HUSK.create(level, EntitySpawnReason.COMMAND);
        companion.setNoAi(true);
        companion.snapTo(owner.getX() + 3, owner.getY(), owner.getZ());
        check(level.addFreshEntity(companion), "附属单位生成失败");
        points = 17;
        PartyApi.attachSubUnit(owner.level().getServer(), owner.getUUID(), companion, entity ->
                SubUnitSnapshot.builder(entity.getUUID(), "沙漠守卫", entity.level().dimension().identifier())
                        .alive(points > 0).revivable(true)
                        .bar(ResourceBarData.health(points, 20))
                        .bar(ResourceBarData.hunger(15))
                        .bar(new ResourceBarData(ENERGY, 7, 20, 0xffa536, 2))
                        .effect(new EffectData(Identifier.parse("minecraft:speed"), 0, -1, false))
                        .build());
        PartyApi.attachSubUnit(owner.level().getServer(), owner.getUUID(), dataId, () ->
                SubUnitSnapshot.builder(dataId, "星火", level.dimension().identifier())
                        .alive(sparkAlive)
                        .portrait(Identifier.parse("minecraft:hud/heart/absorbing_full"))
                        .bar(new ResourceBarData(FOCUS, 12, 20, 0x43e6ac, 3)).build());
    }

    private boolean captureFlash() {
        if (!flashCaptured) {
            var row = cache.rows().get(mc.player.getUUID());
            long elapsed = Util.getMillis() - row.damagedAt(row.data().subUnits().getFirst().id());
            if (elapsed < 400 && elapsed / 100 % 2 == 0) {
                shot("09_units_flash");
                flashCaptured = true;
            }
        }
        return flashCaptured;
    }

    private void extensionSteps() {
        step("挂载附属单位", this::playing, () -> {
            savedX = ClientConfig.x.get();
            savedY = ClientConfig.y.get();
            savedScale = ClientConfig.scale.get();
            ClientConfig.resourceBarOrder.set(List.of());
            ClientConfig.x.set(.06);
            ClientConfig.y.set(.15);
            mc.gui.getChat().clearMessages(false);
            onServer(this::attachUnits);
        });
        step("实体与精灵头像", () -> vitals().subUnits().size() == 2, () -> {
            var hud = new PartyListHudLayer(cache);
            var rows = hud.rows(true, true, true);
            check(rows.size() == 3 && hud.playerRows(true, true, true).size() == 1, "附属单位进入管理页");
            check(rows.get(1).indent() == 6 && rows.get(2).indent() == 6, "缩进错误");
            var bars = rows.getFirst().measure(true, true, true, ClientConfig.EffectMode.ALL).bars();
            check(bars.get(0).entry().id().equals(PartyBarIds.HEALTH) && bars.get(1).entry().id().equals(THIRST), "血条锚点错误");
            var ref = vitals().subUnits().getFirst().entityAvatar().orElseThrow();
            check(mc.level.getEntity(ref.entityId()) != null, "实体未同步");
            shot("07_units_anchored");
            ClientConfig.resourceBarOrder.set(List.of(ENERGY.toString(), PartyBarIds.HUNGER.toString()));
            ClientConfig.x.set(.73);
            ClientConfig.y.set(.56);
            ClientConfig.scale.set(1.45);
        });
        step("配置覆写与缩放", this::playing, () -> {
            var rows = new PartyListHudLayer(cache).rows(true, true, true);
            for (var row : rows.subList(0, 2)) {
                var bars = row.measure(true, true, true, ClientConfig.EffectMode.ALL).bars();
                check(bars.get(0).entry().id().equals(ENERGY) && bars.get(1).entry().id().equals(PartyBarIds.HUNGER), "覆写顺序错误");
            }
            shot("08_units_override");
            onServer(dev -> points = 4);
        });
        step("附属单位受伤", this::captureFlash, () -> {
            shot("10_units_critical");
            onServer(dev -> points = 0);
        });
        step("阵亡头像覆层", () -> !vitals().subUnits().getFirst().alive(), () -> {
            var line = new PartyListHudLayer(cache).rows(true, true, true).get(1)
                    .measure(true, true, true, ClientConfig.EffectMode.ALL);
            check(line.bars().isEmpty() && line.height() == 13 && line.status().equals("等待复活"), "阵亡单位未压缩为等待复活单行");
            shot("11_units_dead");
            onServer(dev -> sparkAlive = false);
        });
        step("不可复活单位死亡摘除", () -> vitals().subUnits().size() == 1, () -> {
            check(!vitals().subUnits().getFirst().alive() && !vitals().subUnits().getFirst().id().equals(dataId)
                    && new PartyListHudLayer(cache).rows(true, true, true).size() == 2, "不可复活单位死亡后仍占行");
            shot("11b_units_expired");
            ClientConfig.showSelf.set(false);
        });
        step("随主人隐藏", this::playing, () -> {
            check(new PartyListHudLayer(cache).rows(ClientConfig.showSelf.get(), true, true).isEmpty(), "附属单位未隐藏");
            shot("12_units_hidden");
            ClientConfig.showSelf.set(true);
            onServer(dev -> companion.discard());
        });
        step("自动摘除与解绑", () -> vitals().subUnits().isEmpty(), () -> {
            check(cache.rows().get(mc.player.getUUID()).unitHits().isEmpty(), "受击缓存残留");
            ClientConfig.resourceBarOrder.set(List.of());
            ClientConfig.x.set(savedX);
            ClientConfig.y.set(savedY);
            ClientConfig.scale.set(savedScale);
        });
        step("解绑后复核", this::playing, () -> {
            shot("13_units_removed");
            PartyClientApi.registerResourceRenderer(PartyBarIds.ARMOR, ResourceBarRenderer.solid());
            var portraitId = Identifier.parse("test:portrait");
            PartyClientApi.registerPortraitRenderer(portraitId, (g, context, x, y, size) -> {
                g.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.parse("rps:heart_purple_full"), x, y, size, size);
                customPortraitDrawn = context.id().equals(dataId);
            });
            onServer(dev -> {
                var dim = dev.level().dimension().identifier();
                distantUnit = SubUnitSnapshot.builder(companion.getUUID(), "远处守卫", dim)
                        .entityAvatar(new EntityAvatarRef(companion.getId(), Identifier.parse("minecraft:husk")))
                        .bar(ResourceBarData.health(14, 20)).build();
                PartyApi.attachSubUnit(dev.level().getServer(), dev.getUUID(), dataId, () ->
                        SubUnitSnapshot.builder(dataId, "星火", dim).portrait(portraitId)
                                .bar(ResourceBarData.armor(10)).build());
            });
        });
        step("展示缓存与自定义头像", () -> vitals().subUnits().size() == 2 && customPortraitDrawn, () -> {
            var ref = vitals().subUnits().getLast().entityAvatar().orElseThrow();
            check(mc.level.getEntity(ref.entityId()) == null, "未使用远距展示实例");
            shot("14_units_preview_custom");
            onServer(dev -> {
                distantUnit = null;
                PartyApi.detachSubUnit(dev.level().getServer(), dev.getUUID(), dataId);
            });
        });
    }

    private void markerSteps() {
        step(
                "生成标记靶场",
                this::playing,
                () -> {
                    markerKey =
                            Arrays.stream(mc.options.keyMappings)
                                    .filter(k -> k.getName().equals("key.rps.marker"))
                                    .findFirst()
                                    .orElseThrow();
                    onServer(
                            dev -> {
                                var world = dev.level();
                                int x = dev.getBlockX(), z = dev.getBlockZ();
                                for (var pos :
                                        BlockPos.betweenClosed(
                                                x - 14, 169, z - 8, x + 14, 169, z + 20))
                                    world.setBlockAndUpdate(
                                            pos, Blocks.GRASS_BLOCK.defaultBlockState());
                                dev.teleportTo(world, x + .5, 170, z + .5, Set.of(), 0, 0, false);
                                int i = 0;
                                for (var type :
                                        List.of(
                                                EntityType.HUSK,
                                                EntityType.CREEPER,
                                                EntityType.PILLAGER,
                                                EntityType.VINDICATOR,
                                                EntityType.SPIDER)) {
                                    Mob mob = type.create(world, EntitySpawnReason.COMMAND);
                                    mob.setNoAi(true);
                                    mob.setPersistenceRequired();
                                    mob.snapTo(
                                            x + .5 + new int[] {0, 4, -4, -7, -9}[i++],
                                            170,
                                            z + 10.5,
                                            180,
                                            0);
                                    check(world.addFreshEntity(mob), "靶场生成失败");
                                    monsters.add(mob);
                                }
                            });
                });
        step(
                "锁定生物",
                () ->
                        playing()
                                && mc.player.getY() == 170
                                && mc.level.getEntity(monsters.getFirst().getId()) != null,
                () -> {
                    mc.gui.getChat().clearMessages(false);
                    wheel(true);
                });
        step(
                "生物轮盘",
                () -> mc.screen instanceof MarkerWheelScreen,
                () -> {
                    shot("01_marker_wheel_entity");
                    mc.screen.keyReleased(new KeyEvent(markerKey.getKey().getValue(), 0, 0));
                });
        step("转移标号", () -> tagged(0, TargetMark.ONE), () -> tag(1, TargetMark.ONE));
        step(
                "同号取消",
                () -> tagged(1, TargetMark.ONE) && markers.marks().size() == 1,
                () -> tag(1, TargetMark.ONE));
        step("死亡前挂标", () -> markers.marks().isEmpty(), () -> tag(4, TargetMark.THREE));
        step(
                "击杀",
                () -> tagged(4, TargetMark.THREE),
                () -> onServer(dev -> monsters.get(4).kill(dev.level())));
        step(
                "死亡自动清理",
                () -> markers.marks().isEmpty(),
                () -> {
                    command("party mark 1");
                    tag(1, TargetMark.TWO);
                    tag(2, TargetMark.STOP);
                    tag(3, TargetMark.STAR);
                    mc.player.setXRot(18);
                });
        step("锁定地面", () -> markers.marks().size() == 4, () -> wheel(false));
        step(
                "方块轮盘",
                () -> mc.screen instanceof MarkerWheelScreen,
                () -> {
                    shot("02_marker_wheel_block");
                    mc.screen.mouseClicked(mouse(mc.screen.width / 2, mc.screen.height / 2 + 63), false);
                    check(mc.screen == null, "点击取消未关闭轮盘");
                });
        step(
                "取消保留标号",
                this::playing,
                () -> {
                    check(
                            markers.marks().size() == 4 && markers.pings().isEmpty(),
                            "取消误清除了标号或发送了标点");
                    wheel(false);
                });
        step(
                "选择星标点",
                () -> mc.screen instanceof MarkerWheelScreen,
                () -> {
                    mc.screen.mouseClicked(mouse(mc.screen.width / 2 - 54, mc.screen.height / 2 + 31), false);
                });
        step(
                "带符号标点",
                () -> !markers.pings().isEmpty(),
                () -> {
                    var ping = ownPing();
                    check(
                            ping.kind() == PingKind.LOCATION
                                    && ping.label()
                                            .equals(
                                                    new MarkerBoard.Label(
                                                            Blocks.GRASS_BLOCK.getDescriptionId(),
                                                            true))
                                    && ping.symbol().orElseThrow() == TargetMark.STAR
                                    && Math.abs(ping.y() - 170.15) < .01,
                            "方块坐标或符号错误");
                    command("party mark clear");
                    mc.player.setXRot(0);
                });
        step(
                "全部清空",
                () -> markers.pings().isEmpty() && markers.marks().isEmpty(),
                () -> {
                    tag(0, TargetMark.ONE);
                    tag(3, TargetMark.STAR);
                    onServer(
                            dev -> {
                                partnerCommand(dev, monsters.get(1), "party mark 2");
                                partnerCommand(dev, monsters.get(2), "party mark stop");
                            });
                });
        step(
                "多怪标号",
                () -> markers.marks().size() == 4,
                () -> {
                    var devId = mc.player.getUUID();
                    int devColor = PartyColors.of(devId), partnerColor = PartyColors.of(partner);
                    LogUtils.getLogger()
                            .info(
                                    "PartyLink 代表色 Dev={}({}) Partner={}({})",
                                    devId,
                                    String.format("0x%08x", devColor),
                                    partner,
                                    String.format("0x%08x", partnerColor));
                    check(devColor != partnerColor, "测试成员代表色冲突");
                    check(
                            markers.marks().stream()
                                            .anyMatch(
                                                    m ->
                                                            m.mark() == TargetMark.ONE
                                                                    && m.ownerId().equals(devId))
                                    && markers.marks().stream()
                                            .anyMatch(
                                                    m ->
                                                            m.mark() == TargetMark.TWO
                                                                    && m.ownerId().equals(partner))
                                    && markers.marks().stream()
                                            .anyMatch(
                                                    m ->
                                                            m.mark() == TargetMark.STOP
                                                                    && m.ownerId().equals(partner))
                                    && markers.marks().stream()
                                            .anyMatch(
                                                    m ->
                                                            m.mark() == TargetMark.STAR
                                                                    && m.ownerId().equals(devId)),
                            "双人挂标归属错误");
                    shot("03_marker_overhead_marks");
                    tap();
                });
        step(
                "短按生物",
                () -> !markers.pings().isEmpty(),
                () -> {
                    var p = ownPing();
                    check(
                            p.kind() == PingKind.TARGET
                                    && p.label()
                                            .equals(
                                                    new MarkerBoard.Label(
                                                            EntityType.HUSK.getDescriptionId(),
                                                            true))
                                    && p.entityId() == monsters.getFirst().getId()
                                    && p.symbol().isEmpty(),
                            "短按未命中生物");
                    mc.player.setXRot(15);
                });
        step(
                "短按地面",
                this::playing,
                () -> {
                    tap();
                    onServer(dev -> partnerCommand(dev, monsters.get(1), "party ping"));
                });
        step(
                "两人标点",
                () -> markers.pings().size() == 2,
                () -> {
                    check(
                            ownPing().kind() == PingKind.LOCATION
                                    && ownPing()
                                            .label()
                                            .equals(
                                                    new MarkerBoard.Label(
                                                            Blocks.GRASS_BLOCK.getDescriptionId(),
                                                            true))
                                    && ownPing().symbol().isEmpty()
                                    && Math.abs(ownPing().y() - 170.15) < .01,
                            "短按地面错误");
                    check(
                            markers.pings().stream()
                                    .anyMatch(
                                            p ->
                                                    p.entityId() == monsters.get(1).getId()
                                                            && p.label()
                                                                    .equals(
                                                                            new MarkerBoard.Label(
                                                                                    EntityType
                                                                                            .CREEPER
                                                                                            .getDescriptionId(),
                                                                                    true))
                                                            && p.senderId().equals(partner)),
                            "队友标点错误");
                    shot("04_ping_in_view");
                    mc.player.setYRot(180);
                    mc.player.setXRot(0);
                });
        step("背身箭头", this::playing, () -> shot("05_ping_edge_arrow"));
    }

    /**
     * 按原版列表使用的比较器检查分类顺序，再滚到末尾核对实际渲染。
     */
    private void openKeyBinds() {
        var screen = new KeyBindsScreen(mc.screen, mc.options);
        mc.setScreen(screen);
        var list = screen.children().stream()
                .filter(KeyBindsList.class::isInstance)
                .map(KeyBindsList.class::cast)
                .findFirst()
                .orElseThrow();
        list.setScrollAmount(list.maxScrollAmount());
        var sorted = Arrays.stream(mc.options.keyMappings).sorted().toList();
        var categories = sorted.stream().map(KeyMapping::getCategory).distinct().toList();
        var category = PartyKeyMappings.CATEGORY;
        int misc = categories.indexOf(KeyMapping.Category.MISC);
        check(misc >= 0 && categories.indexOf(category) > misc, "PartyLink 分类没有排在杂项之后");
        check(category.label().getString().equals("PartyLink"), "分类翻译错误");
        var bindings = sorted.stream().filter(k -> category.equals(k.getCategory())).toList();
        manageKey = bindings.stream().filter(k -> k.getName().equals("key.rps.manage")).findFirst().orElseThrow();
        check(bindings.size() == 2, "PartyLink 分类按键数量不符");
        check(manageKey.matches(new KeyEvent(GLFW.GLFW_KEY_P, 0, 0)), "管理队伍未绑定 P");
        check(bindings.stream().anyMatch(k -> k.getName().equals("key.rps.marker")
                && k.matches(new KeyEvent(GLFW.GLFW_KEY_V, 0, 0))), "队伍标记未绑定 V");
    }

    private void step(String name, BooleanSupplier ready, Runnable action) {
        steps.add(new Step(name, ready, action));
    }

    private boolean title() {
        return mc.screen instanceof TitleScreen && mc.getOverlay() == null;
    }

    private TelemetryDto vitals() {
        return cache.rows().get(mc.player.getUUID()).data();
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
        mc.disconnectFromWorld(net.minecraft.client.multiplayer.ClientLevel.DEFAULT_QUIT_MESSAGE);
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

    private static MouseButtonEvent mouse(double x, double y) {
        return new MouseButtonEvent(x, y, new MouseButtonInfo(0, 0));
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
        check(mc.screen.mouseClicked(mouse(x, y), false), "滑块未响应");
        mc.screen.mouseReleased(mouse(x, y));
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

    private java.util.stream.Stream<Button> buttons(String key) {
        return mc.screen.children().stream()
                .filter(Button.class::isInstance)
                .map(Button.class::cast)
                .filter(
                        b ->
                                b.getMessage().getContents() instanceof TranslatableContents label
                                        && label.getKey().equals(key));
    }

    private Button button(String key, int index) {
        return buttons(key).skip(index).findFirst().orElseThrow();
    }

    private void click(String key) {
        click(key, 0);
    }

    private void click(String key, int index) {
        var button = button(key, index);
        check(mc.screen.mouseClicked(mouse(button.getX() + 5, button.getY() + 5), false), "按钮未响应 " + key);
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
                                    PartyStorage.open(server, PartySavedData.TYPE);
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
        Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> {
            try (image) {
                Files.createDirectories(dir);
                image.writeToFile(dir.resolve(name + ".png"));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }

    @SubscribeEvent
    public void frame(RenderFrameEvent.Post event) {
        if (busy || steps.isEmpty()) {
            return;
        }
        mc = Minecraft.getInstance();
        check(mc.mouseHandler instanceof FreeCursor, "鼠标隔离未加载，停止验收");
        check(
                !mc.mouseHandler.isMouseGrabbed()
                        && GLFW.glfwGetInputMode(mc.getWindow().handle(), GLFW.GLFW_CURSOR)
                                == GLFW.GLFW_CURSOR_NORMAL,
                "验收窗口捕获了鼠标");
        if (mc.screen instanceof net.minecraft.client.gui.screens.AccessibilityOnboardingScreen onboarding) onboarding.onClose();
        if (mc.screen instanceof net.minecraft.client.gui.screens.BackupConfirmScreen) {
            click("selectWorld.backupJoinSkipButton");
            return;
        }
        if (mc.screen instanceof net.minecraft.client.gui.screens.ConfirmScreen confirm
                && confirm.getTitle().equals(Component.translatable("upgradeWorld.done"))) {
            click("gui.yes");
            return;
        }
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
