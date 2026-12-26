package com.pumpkin1zz.partylink.api.telemetry;

import net.minecraft.server.level.ServerPlayer;

import java.util.List;

@FunctionalInterface
public interface SubUnitProvider {
    List<SubUnitSnapshot> sample(ServerPlayer owner);
}
