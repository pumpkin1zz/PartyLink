package com.pumpkin1zz.partylink.api.telemetry;

import net.minecraft.resources.ResourceLocation;

public record EffectData(ResourceLocation id, int amplifier, int ticks, boolean harmful) {}
