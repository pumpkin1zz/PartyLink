package com.pumpkin1zz.partylink.api.client;

import net.minecraft.resources.ResourceLocation;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class PartyClientApi {
    private static final Map<ResourceLocation, ResourceBarRenderer> bars = new ConcurrentHashMap<>();
    private static final Map<ResourceLocation, MemberPortraitRenderer> portraits = new ConcurrentHashMap<>();

    public static void registerResourceRenderer(ResourceLocation id, ResourceBarRenderer renderer) {
        bars.put(id, renderer);
    }

    public static void registerPortraitRenderer(ResourceLocation id, MemberPortraitRenderer renderer) {
        portraits.put(id, renderer);
    }

    public static Optional<ResourceBarRenderer> resourceRenderer(ResourceLocation id) {
        return Optional.ofNullable(bars.get(id));
    }

    public static Optional<MemberPortraitRenderer> portraitRenderer(ResourceLocation id) {
        return Optional.ofNullable(portraits.get(id));
    }
}
