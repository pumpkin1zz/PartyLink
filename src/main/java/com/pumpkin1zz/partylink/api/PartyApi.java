package com.pumpkin1zz.partylink.api;

import com.pumpkin1zz.partylink.api.telemetry.*;
import com.pumpkin1zz.partylink.api.view.*;
import com.pumpkin1zz.partylink.core.model.PartyId;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;

import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.*;

/**
 * 注册项随模组存在，查询仅在对应世界的服务端线程有效。
 */
public abstract class PartyApi {
    private static final List<BarPlacement> bars = new CopyOnWriteArrayList<>();
    private static final List<MemberBadgeProvider> badges = new CopyOnWriteArrayList<>();

    protected static List<MemberResourceProvider> resources() {
        return bars.stream().map(BarPlacement::provider).toList();
    }

    protected static List<MemberBadgeProvider> badges() {
        return List.copyOf(badges);
    }

    public static void registerResourceProvider(MemberResourceProvider provider) {
        bars.add(new BarPlacement(provider, null, false));
    }

    private static final List<MemberPortraitProvider> portraits = new CopyOnWriteArrayList<>();
    private static final List<SubUnitProvider> units = new CopyOnWriteArrayList<>();

    protected static List<BarPlacement> placements() {
        return List.copyOf(bars);
    }
    protected static List<MemberPortraitProvider> portraits() {
        return List.copyOf(portraits);
    }
    protected static List<SubUnitProvider> unitProviders() {
        return List.copyOf(units);
    }

    public static void registerResourceAbove(ResourceLocation anchor, MemberResourceProvider provider) {
        bars.add(new BarPlacement(provider, anchor, true));
    }

    public static void registerResourceBelow(ResourceLocation anchor, MemberResourceProvider provider) {
        bars.add(new BarPlacement(provider, anchor, false));
    }

    public static void registerPortraitProvider(MemberPortraitProvider provider) {
        portraits.add(provider);
    }

    public static void registerSubUnitProvider(SubUnitProvider provider) {
        units.add(provider);
    }

    public interface SubUnitHost {
        void mount(UUID owner, Entity entity, Function<Entity, SubUnitSnapshot> sample);
        void mount(UUID owner, UUID id, Supplier<SubUnitSnapshot> sample);
        void unmount(UUID owner, UUID id);
    }

    public static void attachSubUnit(MinecraftServer server, UUID owner, Entity entity,
            Function<Entity, @Nullable SubUnitSnapshot> sample) {
        if (active instanceof SubUnitHost host && active.server() == server) host.mount(owner, entity, sample);
    }

    public static void attachSubUnit(MinecraftServer server, UUID owner, UUID id,
            Supplier<@Nullable SubUnitSnapshot> sample) {
        if (active instanceof SubUnitHost host && active.server() == server) host.mount(owner, id, sample);
    }

    public static void detachSubUnit(MinecraftServer server, UUID owner, UUID id) {
        if (active instanceof SubUnitHost host && active.server() == server) host.unmount(owner, id);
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
