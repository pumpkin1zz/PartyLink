package com.pumpkin1zz.partylink.client.state;

import net.minecraft.world.entity.player.PlayerSkin;
import com.pumpkin1zz.partylink.core.model.*;
import com.pumpkin1zz.partylink.network.dto.*;
import com.pumpkin1zz.partylink.network.s2c.*;

import net.minecraft.util.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;

import java.util.*;

/**
 * 客户端仅接受服务端投影。效果以接收时的本地游戏刻为起点，邀请则按真实时间过期。
 */
public final class ClientPartyCache {
    public record Row(TelemetryDto data, long receivedTick, long damagedAt, Map<UUID, Long> unitHits) {
        public Row(TelemetryDto data, long receivedTick, long damagedAt) {
            this(data, receivedTick, damagedAt, Map.of());
        }

        public long damagedAt(UUID unit) {
            return unitHits.getOrDefault(unit, -400L);
        }
    }

    private final Map<Identifier, Entity> previews = new HashMap<>();
    private net.minecraft.client.multiplayer.ClientLevel previewLevel;

    public Entity preview(Identifier type) {
        var level = Minecraft.getInstance().level;
        if (previewLevel != level) {
            previews.clear();
            previewLevel = level;
        }
        return previews.computeIfAbsent(type, id ->
                BuiltInRegistries.ENTITY_TYPE.getOptional(id).map(t -> t.create(level, net.minecraft.world.entity.EntitySpawnReason.LOAD)).orElse(null));
    }

    private final Map<UUID, PlayerSkin> skins = new HashMap<>();
    private long feedbackAt;
    private int feedbackColor;

    public int feedbackColor() {
        long remaining = 5000 - (Util.getMillis() - feedbackAt);
        return feedbackColor == 0 || remaining <= 0
                ? 0
                : feedbackColor | ((int) Math.min(255, remaining * 255 / 800) << 24);
    }

    /**
     * 皮肤可能异步加载，在线时持续读取原版玩家信息。离线后沿用本次连接见过的最后一张皮肤。
     */
    public PlayerSkin skin(UUID id) {
        var info = Minecraft.getInstance().getConnection().getPlayerInfo(id);
        if (info != null) {
            skins.put(id, info.getSkin());
        }
        return skins.computeIfAbsent(id, DefaultPlayerSkin::get);
    }

    private void update(TelemetryDto t) {
        var old = rows.get(t.id());
        long hit = old == null ? -400 : old.damagedAt();
        if (old != null && t.hp() < old.data().hp()) {
            hit = Util.getMillis();
        }
        var hits = new HashMap<UUID, Long>();
        if (old != null && !t.subUnits().isEmpty()) {
            var previous = new HashMap<UUID, Float>();
            for (var unit : old.data().subUnits()) {
                unit.health().ifPresent(bar -> previous.put(unit.id(), bar.current()));
            }
            for (var unit : t.subUnits()) {
                unit.health().ifPresent(bar -> {
                    var hp = previous.get(unit.id());
                    if (hp != null && bar.current() < hp) hits.put(unit.id(), Util.getMillis());
                    else if (old.unitHits().containsKey(unit.id())) hits.put(unit.id(), old.damagedAt(unit.id()));
                });
            }
        }
        rows.put(t.id(), new Row(t, Minecraft.getInstance().level.getGameTime(), hit, Map.copyOf(hits)));
    }

    private Optional<PartySnapshot> party = Optional.empty();
    private final Map<UUID, Row> rows = new HashMap<>();
    private List<InviteDto> invites = List.of();
    private long received;
    private int capacity;
    private boolean memberInvites;
    private int revision;
    private Component feedback = Component.empty();

    public Optional<PartySnapshot> party() {
        return party;
    }

    public Map<UUID, Row> rows() {
        return Collections.unmodifiableMap(rows);
    }

    public int capacity() {
        return capacity;
    }

    public boolean memberInvites() {
        return memberInvites;
    }

    public int revision() {
        return revision;
    }

    public Component feedback() {
        return feedback;
    }

    public long remaining(InviteDto i) {
        return i.remainingMillis() - (System.nanoTime() - received) / 1000000;
    }

    public List<InviteDto> invites() {
        return invites.stream().filter(i -> remaining(i) > 0).toList();
    }

    public void clear() {
        party = Optional.empty();
        rows.clear();
        skins.clear();
        previews.clear();
        previewLevel = null;
        invites = List.of();
        feedback = Component.empty();
        feedbackColor = 0;
        feedbackAt = 0;
        capacity = 0;
        memberInvites = false;
        revision++;
    }

    public void receive(CustomPacketPayload packet) {
        var mc = Minecraft.getInstance();
        switch (packet) {
            case SyncPartyStateS2C state -> {
                party = state.party();
                capacity = state.capacity();
                memberInvites = state.memberInvites();
                state.initial().forEach(this::update);
                var ids = state.initial().stream().map(TelemetryDto::id).toList();
                rows.keySet().retainAll(ids);
                ids.forEach(this::skin);
                revision++;
            }
            case SyncTelemetryDeltaS2C delta -> delta.deltas().forEach(this::update);
            case SyncPendingInvitesS2C pending -> {
                invites = pending.invites();
                received = System.nanoTime();
                revision++;
            }
            case PartyFeedbackS2C message -> {
                feedback = Component.translatable(message.translationKey());
                feedbackAt = Util.getMillis();
                feedbackColor = message.error() ? 0xff8088 : 0x70e8ac;
                if (mc.screen == null) {
                    mc.player.sendOverlayMessage(feedback.copy().withColor(feedbackColor));
                }
            }
            default -> throw new IllegalArgumentException(packet.type().toString());
        }
    }
}
