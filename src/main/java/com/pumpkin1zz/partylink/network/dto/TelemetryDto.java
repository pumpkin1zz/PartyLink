package com.pumpkin1zz.partylink.network.dto;

import net.minecraft.resources.ResourceLocation;

import java.util.*;

public record TelemetryDto(
        UUID id,
        float hp,
        float max,
        float shield,
        boolean alive,
        int food,
        int armor,
        ResourceLocation dimension,
        int x,
        int y,
        int z,
        List<Effect> effects,
        List<Bar> bars,
        Optional<ResourceLocation> badge) {
    public TelemetryDto {
        effects = List.copyOf(effects);
        bars = List.copyOf(bars);
    }

    public record Effect(ResourceLocation id, int amplifier, int ticks, boolean harmful) {}

    public record Bar(ResourceLocation id, float current, float max, int color) {}
}
