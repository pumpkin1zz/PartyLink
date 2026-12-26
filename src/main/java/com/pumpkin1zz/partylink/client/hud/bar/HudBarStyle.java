package com.pumpkin1zz.partylink.client.hud.bar;

import com.pumpkin1zz.partylink.network.dto.TelemetryDto.Effect;

import net.minecraft.resources.ResourceLocation;

import java.util.List;

public record HudBarStyle(boolean alive, boolean low, long damagedAt, List<Effect> effects) {
    public boolean has(String effect) {
        var id = ResourceLocation.withDefaultNamespace(effect);
        return effects.stream().anyMatch(e -> e.id().equals(id));
    }

    public String heart() {
        return has("wither") ? "withered_" : has("poison") ? "poisoned_" : "";
    }
    public String food() {
        return has("hunger") ? "_hunger" : "";
    }
}
