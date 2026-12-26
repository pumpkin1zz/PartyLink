package com.pumpkin1zz.partylink.api.client;

import net.minecraft.resources.Identifier;

public record ResourceBarView(Identifier id, float current, float max, int colorRgb) {}
