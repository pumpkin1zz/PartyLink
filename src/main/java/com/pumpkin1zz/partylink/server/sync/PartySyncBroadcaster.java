package com.pumpkin1zz.partylink.server.sync;

import static net.neoforged.neoforge.network.PacketDistributor.sendToPlayer;

import com.pumpkin1zz.partylink.config.ServerConfig;
import com.pumpkin1zz.partylink.core.PartyLedger;
import com.pumpkin1zz.partylink.core.event.PartyDomainEvent;
import com.pumpkin1zz.partylink.core.event.PartyDomainEvent.*;
import com.pumpkin1zz.partylink.core.model.*;
import com.pumpkin1zz.partylink.network.dto.*;
import com.pumpkin1zz.partylink.network.s2c.*;
import com.pumpkin1zz.partylink.server.telemetry.PartyTelemetryTracker;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.*;

/**
 * 结构变化按队伍去重广播。登出事件早于原版移除玩家，接收者以会话在线集为准。
 */
public record PartySyncBroadcaster(
        MinecraftServer server,
        PartyLedger ledger,
        Set<UUID> online,
        PartyTelemetryTracker tracker) {
    private ServerPlayer player(UUID id) {
        return server.getPlayerList().getPlayer(id);
    }

    public void refresh(UUID id) {
        ledger.findParty(id).ifPresent(p -> broadcast(p, true));
        if (online.contains(id)) {
            inbox(id);
        } else {
            tracker.forget(id);
        }
    }

    private void inbox(UUID id) {
        long now = System.currentTimeMillis();
        var entries =
                ledger.pending(id, now).stream()
                        .map(
                                i ->
                                        new InviteDto(
                                                i.partyId(),
                                                ledger.getParty(i.partyId())
                                                        .orElseThrow()
                                                        .leaderName(),
                                                i.expiresAtMillis() - now))
                        .toList();
        sendToPlayer(player(id), new SyncPendingInvitesS2C(entries));
    }

    /**
     * 从同一次操作中归并受影响的队伍和收件箱。退出者先清空投影，再向余下在线成员发送完整结构。
     */
    public void changes(List<PartyDomainEvent> events) {
        var groups = new HashSet<PartyId>();
        var boxes = new HashSet<UUID>();
        for (var e : events) {
            switch (e) {
                case Invitation i -> boxes.add(i.invite().targetId());
                case PartyCreated c -> {
                    groups.add(c.party().partyId());
                    boxes.add(c.party().leaderId());
                }
                case MemberJoined j -> {
                    groups.add(j.party().partyId());
                    boxes.add(j.memberId());
                }
                case MemberLeft l -> {
                    groups.add(l.partyId());
                    tracker.forget(l.memberId());
                    if (online.contains(l.memberId())) {
                        sendToPlayer(player(l.memberId()), state(Optional.empty(), List.of()));
                    }
                }
                case LeaderChanged l -> {
                    groups.add(l.party().partyId());
                    refreshInvites(l.party(), boxes);
                }
                case MemberNameUpdated n -> {
                    groups.add(n.party().partyId());
                    if (n.memberId().equals(n.party().leaderId())) {
                        refreshInvites(n.party(), boxes);
                    }
                }
                case PartyDisbanded ignored -> {}
            }
        }
        groups.forEach(id -> ledger.getParty(id).ifPresent(p -> broadcast(p, true)));
        boxes.stream().filter(online::contains).forEach(this::inbox);
    }

    private void refreshInvites(PartySnapshot p, Set<UUID> boxes) {
        long now = System.currentTimeMillis();
        for (var id : online) {
            if (ledger.pending(id, now).stream().anyMatch(i -> i.partyId().equals(p.partyId()))) {
                boxes.add(id);
            }
        }
    }

    public void sample() {
        var groups = new HashSet<PartyId>();
        for (var id : online) {
            ledger.findParty(id)
                    .ifPresent(
                            p -> {
                                if (groups.add(p.partyId())) {
                                    broadcast(p, false);
                                }
                            });
        }
    }

    private SyncPartyStateS2C state(Optional<PartySnapshot> party, List<TelemetryDto> data) {
        return new SyncPartyStateS2C(
                party, data, ServerConfig.maxMembers.get(), ServerConfig.memberInvites.get());
    }

    private void broadcast(PartySnapshot p, boolean full) {
        var players =
                p.members().stream()
                        .map(PartyMemberRecord::playerId)
                        .filter(online::contains)
                        .map(this::player)
                        .toList();
        var updates =
                players.stream()
                        .flatMap(
                                player ->
                                        tracker
                                                .sample(player, server.getTickCount(), full)
                                                .stream())
                        .toList();
        if (updates.isEmpty()) {
            return;
        }
        var packet = full ? state(Optional.of(p), updates) : new SyncTelemetryDeltaS2C(updates);
        players.forEach(player -> sendToPlayer(player, packet));
    }
}
