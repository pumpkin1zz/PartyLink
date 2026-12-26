package com.pumpkin1zz.partylink.api.client;

import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

public record PortraitContext(UUID id, String name, boolean player, boolean alive, ResourceLocation dimension) {}
