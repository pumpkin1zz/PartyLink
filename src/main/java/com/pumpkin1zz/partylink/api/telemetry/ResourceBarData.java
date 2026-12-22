package com.pumpkin1zz.partylink.api.telemetry;

import net.minecraft.resources.ResourceLocation;

public record ResourceBarData(
        ResourceLocation id, float current, float max, int colorRgb, int displayOrder) {}
