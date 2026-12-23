package com.pumpkin1zz.partylink.feature.marker;

import java.util.*;
import java.util.function.Predicate;

/**
 * 一支队伍一块标记板。实体用 UUID 判定身份，数字编号只用于当前世界内查找。
 * 所有时间均由调用方传入，冷却只随成功发布更新。
 */
public final class MarkerBoard {
    public static final long LIFETIME = 6000;

    public record Target(String dimension, int entityId, UUID uuid) {}

    public record EntityMarkEntry(TargetMark mark, Target target, UUID ownerId) {}

    /**
     * 普通目标携带翻译键，自定义名称携带纯文本。空名称只显示距离。
     */
    public record Label(String value, boolean translated) {}

    public record PingEntry(
            UUID senderId,
            Label label,
            PingKind kind,
            Optional<TargetMark> symbol,
            Target target,
            double x,
            double y,
            double z,
            long createdAt,
            long expiresAt) {}

    private final Map<TargetMark, EntityMarkEntry> marks = new EnumMap<>(TargetMark.class);
    private final Map<UUID, Long> cooldowns = new HashMap<>();
    private final Map<UUID, PingEntry> pings = new LinkedHashMap<>();

    public List<EntityMarkEntry> marks() {
        return List.copyOf(marks.values());
    }

    public List<PingEntry> pings() {
        return List.copyOf(pings.values());
    }

    public boolean empty() {
        return marks.isEmpty() && pings.isEmpty();
    }

    public boolean ping(
            UUID id,
            Label label,
            Optional<TargetMark> symbol,
            Target target,
            double x,
            double y,
            double z,
            long nowMillis) {
        // 主动清除或目标提前死亡也不能绕过发送冷却。
        if (nowMillis < cooldowns.getOrDefault(id, Long.MIN_VALUE)) return false;
        cooldowns.put(id, nowMillis + 800);
        pings.put(
                id,
                new PingEntry(
                        id,
                        label,
                        target.entityId() == -1 ? PingKind.LOCATION : PingKind.TARGET,
                        symbol,
                        target,
                        x,
                        y,
                        z,
                        nowMillis,
                        nowMillis + LIFETIME));
        return true;
    }

    /**
     * 先撤掉目标旧号，再决定是否占用新号。同号重选只执行撤销，不因标记者不同而失效。
     */
    public void toggle(TargetMark mark, Target target, UUID ownerId) {
        var current = marks.get(mark);
        boolean cancel = current != null && current.target().equals(target);
        marks.values().removeIf(m -> m.target().equals(target));
        if (!cancel) marks.put(mark, new EntityMarkEntry(mark, target, ownerId));
    }

    public void clear(UUID operator, int entityId) {
        if (marks.values().removeIf(m -> m.target().entityId() == entityId)) return;
        marks.clear();
        pings.remove(operator);
    }

    public void leave(UUID id) {
        pings.remove(id);
        cooldowns.remove(id);
    }

    public void disband() {
        marks.clear();
        pings.clear();
        cooldowns.clear();
    }

    boolean disposable() {
        return empty() && cooldowns.isEmpty();
    }

    public boolean prune(long nowMillis, Predicate<Target> invalid) {
        cooldowns.values().removeIf(end -> end <= nowMillis);
        boolean changed = marks.values().removeIf(m -> invalid.test(m.target()));
        return pings.values()
                        .removeIf(
                                p ->
                                        p.expiresAt() <= nowMillis
                                                || p.kind() == PingKind.TARGET
                                                        && invalid.test(p.target()))
                || changed;
    }
}
