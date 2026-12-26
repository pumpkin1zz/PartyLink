package com.pumpkin1zz.partylink.api.telemetry;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import org.jetbrains.annotations.Nullable;

public interface MemberPortraitProvider {
    int priority();
    @Nullable ResourceLocation resolvePortrait(ServerPlayer player);
}
