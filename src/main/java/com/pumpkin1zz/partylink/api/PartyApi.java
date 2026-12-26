package com.pumpkin1zz.partylink.api;

import com.pumpkin1zz.partylink.api.telemetry.*;
import com.pumpkin1zz.partylink.api.view.*;
import com.pumpkin1zz.partylink.core.model.PartyId;

import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;

import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.RegisterEvent;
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

    public static void registerResourceAbove(Identifier anchor, MemberResourceProvider provider) {
        bars.add(new BarPlacement(provider, anchor, true));
    }

    public static void registerResourceBelow(Identifier anchor, MemberResourceProvider provider) {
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
        if (active(server).orElse(null) instanceof SubUnitHost host) host.mount(owner, entity, sample);
    }

    public static void attachSubUnit(MinecraftServer server, UUID owner, UUID id,
            Supplier<@Nullable SubUnitSnapshot> sample) {
        if (active(server).orElse(null) instanceof SubUnitHost host) host.mount(owner, id, sample);
    }

    public static void detachSubUnit(MinecraftServer server, UUID owner, UUID id) {
        if (active(server).orElse(null) instanceof SubUnitHost host) host.unmount(owner, id);
    }

    public static void registerBadgeProvider(MemberBadgeProvider provider) {
        badges.add(provider);
    }

    private static final AttachmentType<Optional<PartyApi>> SESSION =
            AttachmentType.<Optional<PartyApi>>builder(Optional::empty).build();

    public static void registerSession(RegisterEvent event) {
        event.register(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Identifier.parse("rps:session"), () -> SESSION);
    }

    private static Optional<PartyApi> active(MinecraftServer server) {
        return server.overworld().getData(SESSION);
    }

    protected final void attach(MinecraftServer server) {
        server.overworld().setData(SESSION, Optional.of(this));
    }

    protected final void detach(MinecraftServer server) {
        server.overworld().removeData(SESSION);
    }

    protected abstract Optional<PartyView> byMember(UUID id);

    protected abstract Optional<PartyView> byId(PartyId id);

    protected abstract Optional<MemberTelemetryView> telemetry(UUID id);

    public static Optional<PartyView> findParty(MinecraftServer server, UUID playerId) {
        return active(server).flatMap(api -> api.byMember(playerId));
    }

    public static Optional<PartyView> getParty(MinecraftServer server, PartyId id) {
        return active(server).flatMap(api -> api.byId(id));
    }

    public static Optional<MemberTelemetryView> getTelemetry(MinecraftServer server, UUID id) {
        return active(server).flatMap(api -> api.telemetry(id));
    }

    public static boolean areInSameParty(MinecraftServer server, UUID a, UUID b) {
        return findParty(server, a).stream()
                .flatMap(p -> p.members().stream())
                .anyMatch(m -> m.playerId().equals(b));
    }
}
