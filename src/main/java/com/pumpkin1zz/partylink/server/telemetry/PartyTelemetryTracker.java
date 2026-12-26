package com.pumpkin1zz.partylink.server.telemetry;

import com.pumpkin1zz.partylink.api.telemetry.*;
import com.pumpkin1zz.partylink.api.view.MemberTelemetryView;
import com.pumpkin1zz.partylink.core.BarOrder;
import com.pumpkin1zz.partylink.network.dto.TelemetryDto.*;
import com.pumpkin1zz.partylink.network.dto.TelemetryDto;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectCategory;

import java.util.*;

/**
 * 只缓存在线队员的上次推送基准，换队、离线时释放。
 */
public final class PartyTelemetryTracker {
    private final Map<UUID, MemberTelemetrySnapshot> sent = new HashMap<>();
    private record Scheduled(MemberResourceProvider provider, int slot) {}

    private final List<Scheduled> resources = new ArrayList<>();
    private final List<MemberBadgeProvider> badges;
    private final List<MemberPortraitProvider> portraits;
    private final List<SubUnitProvider> providers;
    private final SubUnitMountTable mounts;

    public PartyTelemetryTracker(List<BarPlacement> placements, List<MemberBadgeProvider> badges,
            List<MemberPortraitProvider> portraits, List<SubUnitProvider> providers, SubUnitMountTable mounts) {
        this.mounts = mounts;
        this.providers = providers;
        this.badges = badges.stream().sorted(Comparator.comparingInt(MemberBadgeProvider::priority).reversed()).toList();
        this.portraits = portraits.stream().sorted(Comparator.comparingInt(MemberPortraitProvider::priority).reversed()).toList();
        var nodes = new ArrayList<BarOrder.Node<ResourceLocation>>();
        var byId = new HashMap<ResourceLocation, List<MemberResourceProvider>>();
        for (var id : PartyBarIds.BUILT_INS) {
            nodes.add(new BarOrder.Node<>(id, 0, nodes.size(), null, false));
        }
        for (var placement : placements) {
            var provider = placement.provider();
            var id = provider.id();
            if (!PartyBarIds.BUILT_INS.contains(id) && !byId.containsKey(id)) {
                nodes.add(new BarOrder.Node<>(id, 1, provider.displayOrder(), placement.anchor(), placement.above()));
            }
            byId.computeIfAbsent(id, k -> new ArrayList<>()).add(provider);
        }
        int slot = 0;
        for (var id : BarOrder.resolve(nodes)) {
            if (PartyBarIds.BUILT_INS.contains(id)) slot++;
            for (var provider : byId.getOrDefault(id, List.of())) resources.add(new Scheduled(provider, slot));
        }
    }

    public void forget(UUID id) {
        sent.remove(id);
    }

    public Optional<MemberTelemetryView> view(UUID id) {
        return Optional.ofNullable(sent.get(id)).map(MemberTelemetrySnapshot::view);
    }

    private static boolean validId(ResourceLocation id) {
        return id != null && id.toString().length() <= 256;
    }

    private static boolean valid(ResourceBarData bar) {
        return bar != null && validId(bar.id()) && bar.max() > 0 && Float.isFinite(bar.max())
                && bar.current() >= 0 && Float.isFinite(bar.current());
    }

    private static Bar bar(ResourceBarData data, int slot) {
        return new Bar(data.id(), data.current(), data.max(), data.colorRgb(), slot);
    }

    List<Bar> bars(ServerPlayer player) {
        var result = new ArrayList<Bar>();
        for (var entry : resources) {
            var sampled = entry.provider().sample(player);
            if (valid(sampled)) result.add(bar(sampled, entry.slot()));
        }
        return result;
    }

    Optional<ResourceLocation> portrait(ServerPlayer player) {
        return portraits.stream().map(p -> p.resolvePortrait(player))
                .filter(PartyTelemetryTracker::validId).findFirst();
    }

    List<SubUnit> units(UUID owner, ServerPlayer player) {
        var units = new LinkedHashMap<UUID, SubUnit>();
        for (var unit : mounts.sample(owner)) addUnit(units, unit);
        for (var provider : providers) {
            var supplied = provider.sample(player);
            if (supplied != null) supplied.forEach(unit -> addUnit(units, unit));
        }
        return List.copyOf(units.values());
    }

    private static void addUnit(Map<UUID, SubUnit> units, SubUnitSnapshot unit) {
        if (unit == null || !unit.alive() && !unit.revivable()) return;
        if (unit.id() == null || units.containsKey(unit.id()) || unit.name() == null
                || unit.name().isBlank() || unit.name().length() > 256 || !validId(unit.dimension())) return;
        var effects = unit.effects().stream().filter(e -> validId(e.id()) && e.amplifier() >= 0
                && e.amplifier() <= 255 && e.ticks() >= -1).limit(12)
                .map(e -> new Effect(e.id(), e.amplifier(), e.ticks(), e.harmful())).toList();
        var bars = unit.bars().stream().filter(PartyTelemetryTracker::valid).map(b -> bar(b, 0)).toList();
        var avatar = unit.entityAvatar().filter(a -> validId(a.entityType()))
                .map(a -> new EntityAvatar(a.entityId(), a.entityType()));
        units.put(unit.id(), new SubUnit(unit.id(), unit.name(), unit.alive(), unit.dimension(), avatar,
                unit.portrait().filter(PartyTelemetryTracker::validId),
                unit.badge().filter(PartyTelemetryTracker::validId), effects, bars));
    }

    Optional<ResourceLocation> badge(ServerPlayer player) {
        return badges.stream()
                .map(b -> b.resolveBadgeSprite(player))
                .filter(PartyTelemetryTracker::validId)
                .findFirst();
    }

    /**
     * 登录和结构变化先全量建立基准。周期采样只更新已推送的快照，避免微小变化被逐拍抹掉。
     */
    public Optional<TelemetryDto> sample(ServerPlayer player, int tick, boolean full) {
        var effects =
                player.getActiveEffects().stream()
                        .filter(e -> e.isVisible())
                        .map(
                                e ->
                                        new Effect(
                                                e.getEffect().unwrapKey().orElseThrow().location(),
                                                e.getAmplifier(),
                                                e.getDuration(),
                                                e.getEffect().value().getCategory()
                                                        == MobEffectCategory.HARMFUL))
                        .sorted(
                                Comparator.comparing(Effect::harmful)
                                        .reversed()
                                        .thenComparingInt(
                                                e -> e.ticks() < 0 ? Integer.MAX_VALUE : e.ticks())
                                        .thenComparing(Effect::id))
                        .limit(12)
                        .toList();
        var id = player.getUUID();
        var dto =
                new TelemetryDto(
                        id,
                        player.getHealth(),
                        player.getMaxHealth(),
                        player.getAbsorptionAmount(),
                        player.isAlive(),
                        Math.clamp(player.getFoodData().getFoodLevel(), 0, 20),
                        Math.clamp(player.getArmorValue(), 0, 30),
                        player.level().dimension().location(),
                        player.getBlockX(),
                        player.getBlockY(),
                        player.getBlockZ(),
                        effects,
                        bars(player),
                        badge(player), portrait(player), units(id, player));
        var snapshot = new MemberTelemetrySnapshot(dto, tick);
        if (!full && !snapshot.dirty(sent.get(id))) {
            return Optional.empty();
        }
        sent.put(id, snapshot);
        return Optional.of(dto);
    }
}
