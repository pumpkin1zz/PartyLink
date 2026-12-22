package com.pumpkin1zz.partylink.api.telemetry;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import org.jetbrains.annotations.Nullable;

/**
 * 在服务器启动前注册。按显示顺序采样，返回 null 或无效上限时跳过该资源，不占显示名额。
 */
public interface MemberResourceProvider {
    ResourceLocation id();

    int displayOrder();

    @Nullable
    ResourceBarData sample(ServerPlayer player);
}
