package com.pumpkin1zz.partylink.server.telemetry;

import com.pumpkin1zz.partylink.api.telemetry.*;
import com.pumpkin1zz.partylink.api.view.MemberTelemetryView;
import com.pumpkin1zz.partylink.network.dto.TelemetryDto;
import com.pumpkin1zz.partylink.network.dto.TelemetryDto.*;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectCategory;

import java.util.*;

/**
 * 只缓存在线队员的上次推送基准，换队、离线时释放。
 */
public final class PartyTelemetryTracker {
    private final Map<UUID, MemberTelemetrySnapshot> sent = new HashMap<>();
    private final List<MemberResourceProvider> resources;
    private final List<MemberBadgeProvider> badges;

    public PartyTelemetryTracker(
            List<MemberResourceProvider> resources, List<MemberBadgeProvider> badges) {
        this.resources =
                resources.stream()
                        .sorted(
                                Comparator.comparingInt(MemberResourceProvider::displayOrder)
                                        .thenComparing(MemberResourceProvider::id))
                        .toList();
        this.badges =
                badges.stream()
                        .sorted(Comparator.comparingInt(MemberBadgeProvider::priority).reversed())
                        .toList();
    }

    public void forget(UUID id) {
        sent.remove(id);
    }

    public Optional<MemberTelemetryView> view(UUID id) {
        return Optional.ofNullable(sent.get(id)).map(MemberTelemetrySnapshot::view);
    }

    List<Bar> bars(ServerPlayer player) {
        return resources.stream()
                .map(r -> r.sample(player))
                .filter(Objects::nonNull)
                .filter(
                        r ->
                                r.max() > 0
                                        && Float.isFinite(r.max())
                                        && Float.isFinite(r.current())
                                        && r.current() >= 0
                                        && r.id().toString().length() <= 256)
                .limit(2)
                .map(r -> new Bar(r.id(), r.current(), r.max(), r.colorRgb()))
                .toList();
    }

    Optional<ResourceLocation> badge(ServerPlayer player) {
        return badges.stream()
                .map(b -> b.resolveBadgeSprite(player))
                .filter(Objects::nonNull)
                .filter(id -> id.toString().length() <= 256)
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
                        badge(player));
        var snapshot = new MemberTelemetrySnapshot(dto, tick);
        if (!full && !snapshot.dirty(sent.get(id))) {
            return Optional.empty();
        }
        sent.put(id, snapshot);
        return Optional.of(dto);
    }
}
