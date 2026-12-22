package com.pumpkin1zz.partylink.api.telemetry;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import org.jetbrains.annotations.Nullable;

/**
 * 服务端按优先级降序查询 GUI 精灵。返回 null 时继续查询下一个提供者，均为空则不占宽度。
 */
public interface MemberBadgeProvider {
    int priority();

    @Nullable
    ResourceLocation resolveBadgeSprite(ServerPlayer player);
}
