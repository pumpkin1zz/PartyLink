package com.pumpkin1zz.partylink.api.telemetry;

import net.minecraft.resources.Identifier;

import java.util.List;

public final class PartyBarIds {
    public static final Identifier HEALTH = Identifier.parse("rps:health");
    public static final Identifier SHIELD = Identifier.parse("rps:shield");
    public static final Identifier HUNGER = Identifier.parse("rps:hunger");
    public static final Identifier ARMOR = Identifier.parse("rps:armor");
    public static final List<Identifier> BUILT_INS = List.of(HEALTH, SHIELD, HUNGER, ARMOR);
}
