package com.pumpkin1zz.partylink.feature.friendlyfire;

import static net.minecraft.commands.Commands.literal;

import com.pumpkin1zz.partylink.api.PartyApi;
import com.pumpkin1zz.partylink.api.event.PartyEvents;
import com.pumpkin1zz.partylink.config.ServerConfig;
import com.pumpkin1zz.partylink.network.s2c.PartyFeedbackS2C;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.AbstractThrownPotion;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.UUID;

/**
 * 模块只订阅已提交的队伍变更。命令构建时世界尚未加载，执行时才取当前会话。
 */
public final class FriendlyFireModule {
    private FriendlyFireRules rules;

    @SubscribeEvent
    public void start(ServerStartingEvent e) {
        rules = FriendlyFireRules.open(e.getServer());
    }

    @SubscribeEvent
    public void stop(ServerStoppedEvent e) {
        rules = null;
    }

    @SubscribeEvent
    public void created(PartyEvents.Created e) {
        var p = e.change().party();
        boolean allowed = ServerConfig.defaultFriendlyFire.get();
        rules.data().set(p.partyId().value(), allowed);
        rules.sync(p.leaderId(), allowed);
    }

    @SubscribeEvent
    public void joined(PartyEvents.MemberJoined e) {
        rules.sync(e.change().memberId(), rules.allowed(e.change().party().partyId().value()));
    }

    @SubscribeEvent
    public void left(PartyEvents.MemberLeft e) {
        rules.sync(e.change().memberId(), false);
    }

    @SubscribeEvent
    public void disbanded(PartyEvents.Disbanded e) {
        rules.data().remove(e.change().finalParty().partyId().value());
    }

    @SubscribeEvent
    public void login(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            PartyApi.findParty(p.level().getServer(), p.getUUID())
                    .ifPresent(
                            party ->
                                    rules.sync(
                                            p.getUUID(), rules.allowed(party.partyId().value())));
        }
    }

    /**
     * 客户端投影经事件总线交给物理客户端入口，不在公共类中保存静态接收器。
     */
    public static final class Received extends Event {
        public final boolean allowed;

        Received(boolean allowed) {
            this.allowed = allowed;
        }
    }

    public void register(PayloadRegistrar registrar) {
        registrar.playToClient(
                SyncFriendlyFireS2C.TYPE,
                SyncFriendlyFireS2C.CODEC,
                (v, c) -> NeoForge.EVENT_BUS.post(new Received(v.allowed())));
        registrar.playToServer(
                SetFriendlyFireC2S.TYPE,
                SetFriendlyFireC2S.CODEC,
                (v, c) -> {
                    var op = (ServerPlayer) c.player();
                    var result = rules.setFriendlyFire(op, v.allowed());
                    if (!result.success()) {
                        PacketDistributor.sendToPlayer(
                                op, new PartyFeedbackS2C("rps." + result.failure(), true));
                    }
                });
    }

    @SubscribeEvent
    public void commands(RegisterCommandsEvent e) {
        var node =
                literal("friendlyfire")
                        .executes(
                                c -> {
                                    var player = c.getSource().getPlayerOrException();
                                    var party = PartyApi.findParty(player.level().getServer(), player.getUUID());
                                    if (party.isEmpty()) {
                                        c.getSource()
                                                .sendFailure(
                                                        Component.translatable("rps.NOT_IN_PARTY"));
                                        return 0;
                                    }
                                    boolean allowed = rules.allowed(party.get().partyId().value());
                                    c.getSource()
                                            .sendSuccess(
                                                    () ->
                                                            Component.translatable(
                                                                    allowed
                                                                            ? "rps.friendlyfire.query.on"
                                                                            : "rps.friendlyfire.query.off"),
                                                    false);
                                    return 1;
                                });
        for (boolean allowed : new boolean[] {true, false}) {
            node.then(
                    literal(allowed ? "on" : "off")
                            .executes(
                                    c -> {
                                        var result =
                                                rules.setFriendlyFire(
                                                        c.getSource().getPlayerOrException(),
                                                        allowed);
                                        if (!result.success()) {
                                            c.getSource()
                                                    .sendFailure(
                                                            Component.translatable(
                                                                    "rps." + result.failure()));
                                            return 0;
                                        }
                                        c.getSource()
                                                .sendSuccess(
                                                        () ->
                                                                Component.translatable(
                                                                        FriendlyFireRules.feedback(
                                                                                allowed)),
                                                        false);
                                        return 1;
                                    }));
        }
        e.getDispatcher().register(literal("party").then(node));
    }

    /**
     * 投射物最多向上追踪一层，宠物直接读取主人 UUID，主人离线也有效。
     */
    private static UUID resolveOwner(Entity entity) {
        if (entity instanceof TraceableEntity trace && !(entity instanceof OwnableEntity)) {
            entity = trace.getOwner();
        }
        if (entity instanceof Player player) {
            return player.getUUID();
        }
        if (!(entity instanceof OwnableEntity pet)) return null;
        var owner = pet.getOwnerReference();
        return owner == null ? null : owner.getUUID();
    }

    private boolean blocked(Entity attacker, Entity victim) {
        return FriendlyFirePolicy.blocks(
                resolveOwner(attacker),
                resolveOwner(victim),
                id -> PartyApi.findParty(rules.server(), id),
                rules::allowed);
    }

    @SubscribeEvent
    public void attack(AttackEntityEvent e) {
        if (!e.getEntity().level().isClientSide() && blocked(e.getEntity(), e.getTarget())) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void damage(LivingIncomingDamageEvent e) {
        if (e.getEntity().level().isClientSide()) {
            return;
        }
        var source = e.getSource();
        var direct = source.getDirectEntity();
        if (FriendlyFirePolicy.bypass(
                direct instanceof AbstractThrownPotion, direct instanceof AreaEffectCloud)) {
            return;
        }
        if (blocked(source.getEntity() != null ? source.getEntity() : direct, e.getEntity())) {
            e.setCanceled(true);
        }
    }

    /**
     * Mob.setTarget 只在事件未取消时写入新目标，因此必须显式置空才能清掉旧仇恨。
     */
    @SubscribeEvent
    public void target(LivingChangeTargetEvent e) {
        var pet = e.getEntity();
        var target = e.getNewAboutToBeSetTarget();
        if (!pet.level().isClientSide()
                && pet instanceof OwnableEntity
                && target != null
                && blocked(pet, target)) {
            e.setNewAboutToBeSetTarget(null);
        }
    }
}
