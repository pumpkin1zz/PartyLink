package com.pumpkin1zz.partylink.api.telemetry;

import net.minecraft.resources.Identifier;

public record EffectData(Identifier id, int amplifier, int ticks, boolean harmful) {}
