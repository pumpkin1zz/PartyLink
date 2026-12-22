package com.pumpkin1zz.partylink.network.c2s;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record CreatePartyC2S() implements CustomPacketPayload {
    public static final Type<CreatePartyC2S> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("rps", "create"));
    public static final StreamCodec<FriendlyByteBuf, CreatePartyC2S> CODEC =
            StreamCodec.of((b, v) -> {}, b -> new CreatePartyC2S());

    public Type<CreatePartyC2S> type() {
        return TYPE;
    }
}
