package com.pumpkin1zz.partylink.network.dto;

import com.pumpkin1zz.partylink.api.telemetry.PartyBarIds;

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
        Optional<ResourceLocation> badge, Optional<ResourceLocation> portrait, List<SubUnit> subUnits) {
    public TelemetryDto {
        subUnits = List.copyOf(subUnits);
        effects = List.copyOf(effects);
        bars = List.copyOf(bars);
    }

    public record Effect(ResourceLocation id, int amplifier, int ticks, boolean harmful) {}

    public record Bar(ResourceLocation id, float current, float max, int color, int slot) {}

    public record EntityAvatar(int entityId, ResourceLocation entityType) {}

    public record SubUnit(UUID id, String name, boolean alive, ResourceLocation dimension,
            Optional<EntityAvatar> entityAvatar, Optional<ResourceLocation> portrait,
            Optional<ResourceLocation> badge, List<Effect> effects, List<Bar> bars) {
        public SubUnit {
            effects = List.copyOf(effects);
            bars = List.copyOf(bars);
        }

        public Optional<Bar> health() {
            return bars.stream().filter(b -> b.id().equals(PartyBarIds.HEALTH)).findFirst();
        }
    }
}
