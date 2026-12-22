package com.pumpkin1zz.partylink.core;

import static com.pumpkin1zz.partylink.core.PartyFailure.*;
import static com.pumpkin1zz.partylink.core.PartyResult.*;

import com.pumpkin1zz.partylink.core.event.PartyDomainEvent;
import com.pumpkin1zz.partylink.core.event.PartyDomainEvent.*;
import com.pumpkin1zz.partylink.core.model.*;

import java.util.*;

/**
 * 服务端线程独占。队伍以不可变快照替换，反向索引只在增减成员时变更。
 * 邀请以目标与队伍为联合键，不预占名额。
 */
public final class PartyLedger {
    public record Rules(int maxMembers, long inviteMillis, boolean memberInvites) {}

    private final Rules rules;
    private final Map<PartyId, PartySnapshot> parties = new LinkedHashMap<>();
    private final Map<UUID, PartyId> index = new HashMap<>();
    private final Map<UUID, Map<PartyId, PartyInvite>> invites = new HashMap<>();

    /**
     * 从静态档案重建反向索引。队长必须在队中，同一玩家只能出现一次，入队顺序严格递增。
     */
    public PartyLedger(Rules rules, Collection<PartySnapshot> saved) {
        this.rules = rules;
        for (var p : saved) {
            if (parties.put(p.partyId(), p) != null) {
                throw new IllegalArgumentException("重复队伍");
            }
            int previous = -1;
            for (var m : p.members()) {
                if (index.put(m.playerId(), p.partyId()) != null || m.joinedOrder() <= previous) {
                    throw new IllegalArgumentException("成员或顺序冲突");
                }
                previous = m.joinedOrder();
            }
            if (!p.partyId().equals(index.get(p.leaderId()))) {
                throw new IllegalArgumentException("队长缺失");
            }
        }
    }

    public Collection<PartySnapshot> parties() {
        return Collections.unmodifiableCollection(parties.values());
    }

    public Optional<PartySnapshot> findParty(UUID id) {
        return getParty(index.get(id));
    }

    public Optional<PartySnapshot> getParty(PartyId id) {
        return Optional.ofNullable(parties.get(id));
    }

    public List<PartyInvite> pending(UUID id, long nowMillis) {
        return invites.getOrDefault(id, Map.of()).values().stream()
                .filter(i -> i.expiresAtMillis() > nowMillis)
                .toList();
    }

    public List<PartyDomainEvent> expire(long nowMillis) {
        var events = new ArrayList<PartyDomainEvent>();
        for (var box : invites.values()) {
            box.values()
                    .removeIf(
                            invite -> {
                                if (invite.expiresAtMillis() > nowMillis) {
                                    return false;
                                }
                                events.add(new InviteExpired(invite));
                                return true;
                            });
        }
        invites.values().removeIf(Map::isEmpty);
        return List.copyOf(events);
    }

    private PartySnapshot put(PartyId id, UUID leader, List<PartyMemberRecord> members) {
        var p = new PartySnapshot(id, leader, members);
        parties.put(id, p);
        return p;
    }

    public PartyResult<PartySnapshot> createParty(UUID creator, String name) {
        if (index.containsKey(creator)) {
            return fail(ALREADY_IN_PARTY);
        }
        var id = new PartyId(UUID.randomUUID());
        index.put(creator, id);
        invites.remove(creator);
        var p = put(id, creator, List.of(new PartyMemberRecord(creator, name, 0)));
        return ok(p, new PartyCreated(p));
    }

    /**
     * 先验证目标、权限和容量，全部通过才允许自动建队，避免失败操作留下单人队伍。
     */
    public PartyResult<PartyInvite> invite(
            UUID actor, String name, UUID target, String targetName, long nowMillis) {
        if (actor.equals(target)) {
            return fail(CANNOT_INVITE_SELF);
        }
        if (index.containsKey(target)) {
            return fail(TARGET_ALREADY_IN_PARTY);
        }
        var p = parties.get(index.get(actor));
        if (p != null) {
            if (!rules.memberInvites && !actor.equals(p.leaderId())) {
                return fail(NOT_LEADER);
            }
            if (p.members().size() >= rules.maxMembers) {
                return fail(PARTY_FULL);
            }
            if (valid(target, p.partyId(), nowMillis).isPresent()) {
                return fail(INVITE_ALREADY_PENDING);
            }
        }
        if (pending(target, nowMillis).size() >= PartyInvite.MAX_PENDING) {
            return fail(TOO_MANY_INVITES);
        }
        var events = new ArrayList<PartyDomainEvent>();
        if (p == null) {
            var created = createParty(actor, name);
            events.addAll(created.events());
            p = created.value();
        }
        var invite = new PartyInvite(p.partyId(), actor, target, nowMillis + rules.inviteMillis);
        invites.computeIfAbsent(target, k -> new LinkedHashMap<>()).put(p.partyId(), invite);
        events.add(new InviteCreated(invite));
        return new PartyResult<>(invite, null, events);
    }

    private Optional<PartyInvite> valid(UUID id, PartyId party, long nowMillis) {
        return Optional.ofNullable(invites.getOrDefault(id, Map.of()).get(party))
                .filter(i -> i.expiresAtMillis() > nowMillis);
    }

    /**
     * 邀请不锁定位置。接受时重新核对容量，成功后一次性撤销目标收到的所有邀请。
     */
    public PartyResult<PartySnapshot> acceptInvite(
            UUID target, String name, PartyId id, long nowMillis) {
        if (index.containsKey(target)) {
            return fail(ALREADY_IN_PARTY);
        }
        if (valid(target, id, nowMillis).isEmpty()) {
            return fail(INVITE_EXPIRED_OR_MISSING);
        }
        var p = parties.get(id);
        if (p.members().size() >= rules.maxMembers) {
            return fail(PARTY_FULL);
        }
        var members = new ArrayList<>(p.members());
        members.add(new PartyMemberRecord(target, name, members.getLast().joinedOrder() + 1));
        index.put(target, id);
        invites.remove(target);
        var next = put(id, p.leaderId(), members);
        return ok(next, new MemberJoined(next, target));
    }

    public PartyResult<PartyInvite> declineInvite(UUID target, PartyId id, long nowMillis) {
        var invite = valid(target, id, nowMillis);
        if (invite.isEmpty()) {
            return fail(INVITE_EXPIRED_OR_MISSING);
        }
        invites.get(target).remove(id);
        return ok(invite.get(), new InviteDeclined(invite.get()));
    }

    public PartyResult<Void> leave(UUID member, Set<UUID> online) {
        var p = parties.get(index.get(member));
        if (p == null) {
            return fail(NOT_IN_PARTY);
        }
        if (p.members().size() == 1) {
            return dissolve(p, false, LeaveReason.VOLUNTARY);
        }
        return remove(p, member, online, LeaveReason.VOLUNTARY);
    }

    /**
     * 只在仍有成员时调用。队长主动退出时按入队顺序优先选在线成员，全员离线则选最早加入者。
     */
    private PartyResult<Void> remove(
            PartySnapshot p, UUID id, Set<UUID> online, LeaveReason reason) {
        index.remove(id);
        var remaining = p.members().stream().filter(m -> !m.playerId().equals(id)).toList();
        var left = new MemberLeft(p.partyId(), id, reason);
        if (!id.equals(p.leaderId())) {
            put(p.partyId(), p.leaderId(), remaining);
            return ok(null, left);
        }
        var leader =
                remaining.stream()
                        .map(PartyMemberRecord::playerId)
                        .filter(online::contains)
                        .findFirst()
                        .orElse(remaining.getFirst().playerId());
        var next = put(p.partyId(), leader, remaining);
        return ok(null, left, new LeaderChanged(next, id, leader, false));
    }

    private PartyFailure permission(UUID actor, UUID target) {
        var p = parties.get(index.get(actor));
        if (p == null) {
            return NOT_IN_PARTY;
        }
        if (!actor.equals(p.leaderId())) {
            return NOT_LEADER;
        }
        if (!p.partyId().equals(index.get(target))) {
            return TARGET_NOT_IN_PARTY;
        }
        return null;
    }

    public PartyResult<Void> kick(UUID actor, UUID target) {
        var error = permission(actor, target);
        if (error != null) {
            return fail(error);
        }
        if (actor.equals(target)) {
            return fail(CANNOT_KICK_SELF);
        }
        return remove(parties.get(index.get(actor)), target, Set.of(), LeaveReason.KICKED);
    }

    public PartyResult<PartySnapshot> transferLeader(UUID actor, UUID target) {
        var error = permission(actor, target);
        return error == null
                ? transfer(parties.get(index.get(target)), target, false)
                : fail(error);
    }

    public PartyResult<PartySnapshot> adminTransferLeader(UUID target) {
        var p = parties.get(index.get(target));
        return p == null ? fail(TARGET_NOT_IN_PARTY) : transfer(p, target, true);
    }

    private PartyResult<PartySnapshot> transfer(PartySnapshot p, UUID target, boolean forced) {
        if (p.leaderId().equals(target)) {
            return fail(ALREADY_LEADER);
        }
        var next = put(p.partyId(), target, p.members());
        return ok(next, new LeaderChanged(next, p.leaderId(), target, forced));
    }

    public PartyResult<Void> disband(UUID actor) {
        var error = permission(actor, actor);
        if (error != null) {
            return fail(error);
        }
        return dissolve(parties.get(index.get(actor)), false, LeaveReason.DISBANDED);
    }

    public PartyResult<Void> adminDisband(PartyId id) {
        var p = parties.get(id);
        return p == null ? fail(PARTY_NOT_FOUND) : dissolve(p, true, LeaveReason.DISBANDED);
    }

    /**
     * 最后一人离开与显式解散共享清理路径。事件保留解散前的档案，永不发布空队伍。
     */
    private PartyResult<Void> dissolve(PartySnapshot p, boolean forced, LeaveReason reason) {
        parties.remove(p.partyId());
        var events = new ArrayList<PartyDomainEvent>();
        for (var m : p.members()) {
            index.remove(m.playerId());
            events.add(new MemberLeft(p.partyId(), m.playerId(), reason));
        }
        for (var box : invites.values()) {
            var i = box.remove(p.partyId());
            if (i != null) {
                events.add(new InviteExpired(i));
            }
        }
        events.add(new PartyDisbanded(p, forced));
        return new PartyResult<>(null, null, events);
    }

    public PartyResult<Void> updateKnownName(UUID id, String name) {
        var p = parties.get(index.get(id));
        if (p == null) {
            return fail(NOT_IN_PARTY);
        }
        var members = new ArrayList<>(p.members());
        for (int i = 0; i < members.size(); i++) {
            var m = members.get(i);
            if (!m.playerId().equals(id) || m.lastKnownName().equals(name)) {
                continue;
            }
            members.set(i, new PartyMemberRecord(id, name, m.joinedOrder()));
            var next = put(p.partyId(), p.leaderId(), members);
            return ok(null, new MemberNameUpdated(next, id, m.lastKnownName(), name));
        }
        return ok(null);
    }
}
