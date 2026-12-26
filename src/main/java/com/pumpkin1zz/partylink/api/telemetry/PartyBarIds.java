package com.pumpkin1zz.partylink.api.telemetry;

import net.minecraft.resources.ResourceLocation;

import java.util.List;

public final class PartyBarIds {
    public static final ResourceLocation HEALTH = ResourceLocation.parse("rps:health");
    public static final ResourceLocation SHIELD = ResourceLocation.parse("rps:shield");
    public static final ResourceLocation HUNGER = ResourceLocation.parse("rps:hunger");
    public static final ResourceLocation ARMOR = ResourceLocation.parse("rps:armor");
    public static final List<ResourceLocation> BUILT_INS = List.of(HEALTH, SHIELD, HUNGER, ARMOR);
}
