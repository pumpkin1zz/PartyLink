package com.pumpkin1zz.partylink.api.telemetry;

import net.minecraft.resources.ResourceLocation;

public record BarPlacement(MemberResourceProvider provider, ResourceLocation anchor, boolean above) {}
