package com.pumpkin1zz.partylink.api.telemetry;

import net.minecraft.resources.Identifier;

public record BarPlacement(MemberResourceProvider provider, Identifier anchor, boolean above) {}
