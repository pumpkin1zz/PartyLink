package com.pumpkin1zz.partylink.api.client;

import net.minecraft.resources.Identifier;

import java.util.UUID;

public record PortraitContext(UUID id, String name, boolean player, boolean alive, Identifier dimension) {}
