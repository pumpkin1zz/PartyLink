package com.pumpkin1zz.partylink.server;

import static com.pumpkin1zz.partylink.core.PartyFailure.*;

import com.pumpkin1zz.partylink.api.PartyApi;
import com.pumpkin1zz.partylink.api.event.PartyEvents;
import com.pumpkin1zz.partylink.api.telemetry.SubUnitSnapshot;
import com.pumpkin1zz.partylink.api.view.*;
import com.pumpkin1zz.partylink.config.ServerConfig;
import com.pumpkin1zz.partylink.core.*;
import com.pumpkin1zz.partylink.core.event.PartyDomainEvent.*;
import com.pumpkin1zz.partylink.core.event.PartyDomainEvent;
import com.pumpkin1zz.partylink.core.model.*;
import com.pumpkin1zz.partylink.server.storage.PartySavedData;
import com.pumpkin1zz.partylink.server.sync.PartySyncBroadcaster;
import com.pumpkin1zz.partylink.server.telemetry.PartyTelemetryTracker;
import com.pumpkin1zz.partylink.server.telemetry.SubUnitMountTable;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.common.NeoForge;

import java.util.*;
import java.util.function.*;

/**
 * 每次启动独立装配。命令、界面和登录事件在同一线程提交，先更新存档再发布事件。
 */
public final class PartyServerRuntime extends PartyApi implements PartyApi.SubUnitHost {
    private final SubUnitMountTable mounts = new SubUnitMountTable();
    private final PartyTelemetryTracker tracker = new PartyTelemetryTracker(
            placements(), badges(), portraits(), unitProviders(), mounts);
    private final PartySyncBroadcaster sync;
    private final MinecraftServer server;
    private final PartyLedger ledger;
    private final PartySavedData saved;
    private final Set<UUID> online = new HashSet<>();

    public PartyServerRuntime(MinecraftServer server) {
        this.server = server;
        saved =
                server.overworld()
                        .getDataStorage()
                        .computeIfAbsent(PartySavedData.FACTORY, "rps_parties");
        ledger =
                new PartyLedger(
                        new PartyLedger.Rules(
                                ServerConfig.maxMembers.get(),
                                1000L * ServerConfig.inviteSeconds.get(),
                                ServerConfig.memberInvites.get()),
                        saved.parties());
        sync = new PartySyncBroadcaster(server, ledger, online, tracker);
        attach();
    }

    public void mount(UUID owner, Entity entity, Function<Entity, SubUnitSnapshot> sample) {
        mounts.attach(server, owner, entity, sample);
    }

    public void mount(UUID owner, UUID id, Supplier<SubUnitSnapshot> sample) {
        mounts.attach(owner, id, sample);
    }

    public void unmount(UUID owner, UUID id) {
        mounts.detach(owner, id);
    }

    public void close() {
        detach();
    }

    protected MinecraftServer server() {
        return server;
    }

    protected Optional<PartyView> byMember(UUID id) {
        return ledger.findParty(id).map(PartyView::of);
    }

    protected Optional<PartyView> byId(PartyId id) {
        return ledger.getParty(id).map(PartyView::of);
    }

    protected Optional<MemberTelemetryView> telemetry(UUID id) {
        return tracker.view(id);
    }

    public Optional<PartySnapshot> party(UUID id) {
        return ledger.findParty(id);
    }

    public Collection<PartySnapshot> parties() {
        return ledger.parties();
    }

    public List<PartySnapshot> invitations(UUID id) {
        return ledger.pending(id, System.currentTimeMillis()).stream()
                .map(i -> ledger.getParty(i.partyId()).orElseThrow())
                .toList();
    }

    public void login(ServerPlayer player) {
        var id = player.getUUID();
        online.add(id);
        var events = ledger.updateKnownName(id, player.getGameProfile().getName()).events();
        if (events.isEmpty()) {
            sync.refresh(id);
        } else {
            commit(events);
        }
    }

    public void logout(UUID id) {
        online.remove(id);
        sync.refresh(id);
    }

    public void tick() {
        if (server.getTickCount() % ServerConfig.sampleTicks.get() == 0) {
            sync.sample();
        }
        if (server.getTickCount() % 20 == 0) {
            commit(ledger.expire(System.currentTimeMillis()));
        }
    }

    /**
     * 指令与网络共用的玩家入口。操作者始终为服务端取得的玩家，管理员操作由独立的权限节点进入。
     */
    public PartyResult<?> execute(ServerPlayer player, String action, UUID target) {
        var id = player.getUUID();
        String name = player.getGameProfile().getName();
        long now = System.currentTimeMillis();
        PartyResult<?> result =
                switch (action) {
                    case "create" -> ledger.createParty(id, name);
                    case "invite" -> {
                        var other = server.getPlayerList().getPlayer(target);
                        yield other == null
                                ? PartyResult.fail(TARGET_OFFLINE)
                                : ledger.invite(
                                        id, name, target, other.getGameProfile().getName(), now);
                    }
                    case "accept" -> ledger.acceptInvite(id, name, new PartyId(target), now);
                    case "decline" -> ledger.declineInvite(id, new PartyId(target), now);
                    case "leave" -> ledger.leave(id, online);
                    case "kick" -> ledger.kick(id, target);
                    case "promote" -> ledger.transferLeader(id, target);
                    case "disband" -> ledger.disband(id);
                    default -> throw new IllegalArgumentException(action);
                };
        commit(result.events());
        return result;
    }

    public PartyResult<?> admin(UUID id, boolean transfer) {
        var result =
                transfer
                        ? ledger.adminTransferLeader(id)
                        : ledger.adminDisband(party(id).orElseThrow().partyId());
        commit(result.events());
        return result;
    }

    /**
     * 先提交静态结构和网络投影，再按领域顺序通知监听者。邀请变化不触发存档写入。
     */
    private void commit(List<PartyDomainEvent> events) {
        if (events.isEmpty()) {
            return;
        }
        if (events.stream().anyMatch(e -> !(e instanceof Invitation))) {
            saved.replace(ledger.parties());
        }
        sync.changes(events);
        for (var e : events) {
            switch (e) {
                case PartyCreated c -> NeoForge.EVENT_BUS.post(new PartyEvents.Created(server, c));
                case MemberJoined c ->
                        NeoForge.EVENT_BUS.post(new PartyEvents.MemberJoined(server, c));
                case MemberLeft c -> NeoForge.EVENT_BUS.post(new PartyEvents.MemberLeft(server, c));
                case LeaderChanged c ->
                        NeoForge.EVENT_BUS.post(new PartyEvents.LeaderChanged(server, c));
                case PartyDisbanded c ->
                        NeoForge.EVENT_BUS.post(new PartyEvents.Disbanded(server, c));
                case InviteCreated c -> {
                    var p = ledger.getParty(c.invite().partyId()).orElseThrow();
                    server.getPlayerList()
                            .getPlayer(c.invite().targetId())
                            .sendSystemMessage(
                                    Component.translatable("rps.invited", p.leaderName())
                                            .append(choice("accept", p, ChatFormatting.GREEN))
                                            .append(choice("decline", p, ChatFormatting.RED)));
                }
                case InviteDeclined c -> {
                    var inviter = server.getPlayerList().getPlayer(c.invite().inviterId());
                    if (inviter != null) {
                        inviter.sendSystemMessage(Component.translatable("rps.declined"));
                    }
                }
                case InviteExpired ignored -> {}
                case MemberNameUpdated ignored -> {}
            }
        }
    }

    private Component choice(String key, PartySnapshot party, ChatFormatting color) {
        var click =
                new ClickEvent(
                        ClickEvent.Action.RUN_COMMAND, "/party " + key + " " + party.leaderName());
        return Component.literal(" [")
                .append(Component.translatable("rps." + key))
                .append("]")
                .withStyle(s -> s.withColor(color).withClickEvent(click));
    }

    public Component info(UUID id) {
        var p = party(id).orElseThrow();
        var text =
                Component.literal(
                        "PartyLink • "
                                + p.members().size()
                                + " / "
                                + ServerConfig.maxMembers.get());
        for (var m : p.members()) {
            text.append(
                            "\n"
                                    + (m.playerId().equals(p.leaderId()) ? "★ " : "  ")
                                    + m.lastKnownName()
                                    + "  ")
                    .append(
                            Component.translatable(
                                    online.contains(m.playerId()) ? "rps.online" : "rps.offline"));
        }
        return text;
    }
}
