package com.pumpkin1zz.partylink.api.client;

import net.minecraft.resources.Identifier;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class PartyClientApi {
    private static final Map<Identifier, ResourceBarRenderer> bars = new ConcurrentHashMap<>();
    private static final Map<Identifier, MemberPortraitRenderer> portraits = new ConcurrentHashMap<>();

    public static void registerResourceRenderer(Identifier id, ResourceBarRenderer renderer) {
        bars.put(id, renderer);
    }

    public static void registerPortraitRenderer(Identifier id, MemberPortraitRenderer renderer) {
        portraits.put(id, renderer);
    }

    public static Optional<ResourceBarRenderer> resourceRenderer(Identifier id) {
        return Optional.ofNullable(bars.get(id));
    }

    public static Optional<MemberPortraitRenderer> portraitRenderer(Identifier id) {
        return Optional.ofNullable(portraits.get(id));
    }
}
