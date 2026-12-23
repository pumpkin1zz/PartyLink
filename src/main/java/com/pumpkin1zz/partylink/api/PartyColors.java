package com.pumpkin1zz.partylink.api;

import java.util.UUID;

/**
 * 玩家代表色工具，零 Minecraft 依赖。
 * 精确复刻 MC 1.21.6 原版 {@code LocatorBar} 配色：{@code ARGB.setBrightness(ARGB.color(255, uuid.hashCode()), 0.9F)}。
 * 未来升级到 1.21.6+ 时，只需在内部直接委托原版 {@code Waypoint} / {@code ARGB.setBrightness}。
 */
public final class PartyColors {
    private static final float BRIGHTNESS = 0.9f;

    private PartyColors() {}

    /**
     * 取玩家 UUID 哈希低 24 位作为基础 RGB，保持 HSV 色相与饱和度不变并将亮度锁定为 0.9。
     */
    public static int of(UUID playerId) {
        int hash = playerId.hashCode();
        int r = (hash >>> 16) & 0xff;
        int g = (hash >>> 8) & 0xff;
        int b = hash & 0xff;
        int max = Math.max(r, Math.max(g, b));
        if (max == 0) return 0xffe6e6e6;
        float scale = (255f * BRIGHTNESS) / max;
        int nr = Math.round(r * scale);
        int ng = Math.round(g * scale);
        int nb = Math.round(b * scale);
        return 0xff000000 | (nr << 16) | (ng << 8) | nb;
    }
}
