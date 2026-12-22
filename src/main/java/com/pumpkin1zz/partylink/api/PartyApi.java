package com.pumpkin1zz.partylink.api;

import com.pumpkin1zz.partylink.api.telemetry.*;
import com.pumpkin1zz.partylink.api.view.*;
import com.pumpkin1zz.partylink.core.model.PartyId;

import net.minecraft.server.MinecraftServer;

import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 注册项随模组存在，查询仅在对应世界的服务端线程有效。
 */
public abstract class PartyApi {
    private static final List<MemberResourceProvider> bars = new CopyOnWriteArrayList<>();
    private static final List<MemberBadgeProvider> badges = new CopyOnWriteArrayList<>();

    protected static List<MemberResourceProvider> resources() {
        return List.copyOf(bars);
    }

    protected static List<MemberBadgeProvider> badges() {
        return List.copyOf(badges);
    }

    public static void registerResourceProvider(MemberResourceProvider provider) {
        bars.add(provider);
    }

    public static void registerBadgeProvider(MemberBadgeProvider provider) {
        badges.add(provider);
    }

    private static PartyApi active;

    protected final void attach() {
        active = this;
    }

    protected final void detach() {
        active = null;
    }

    protected abstract MinecraftServer server();

    protected abstract Optional<PartyView> byMember(UUID id);

    protected abstract Optional<PartyView> byId(PartyId id);

    protected abstract Optional<MemberTelemetryView> telemetry(UUID id);

    public static Optional<PartyView> findParty(MinecraftServer server, UUID playerId) {
        return active != null && active.server() == server
                ? active.byMember(playerId)
                : Optional.empty();
    }

    public static Optional<PartyView> getParty(MinecraftServer server, PartyId id) {
        return active != null && active.server() == server ? active.byId(id) : Optional.empty();
    }

    public static Optional<MemberTelemetryView> getTelemetry(MinecraftServer server, UUID id) {
        return active != null && active.server() == server
                ? active.telemetry(id)
                : Optional.empty();
    }

    public static boolean areInSameParty(MinecraftServer server, UUID a, UUID b) {
        return findParty(server, a).stream()
                .flatMap(p -> p.members().stream())
                .anyMatch(m -> m.playerId().equals(b));
    }
}
