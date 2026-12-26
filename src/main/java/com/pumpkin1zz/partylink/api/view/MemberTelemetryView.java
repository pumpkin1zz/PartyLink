package com.pumpkin1zz.partylink.api.view;

import net.minecraft.resources.Identifier;

import java.util.UUID;

public record MemberTelemetryView(
        UUID playerId,
        float health,
        float maxHealth,
        float absorption,
        boolean alive,
        int food,
        int armor,
        Identifier dimension,
        int x,
        int y,
        int z) {}
