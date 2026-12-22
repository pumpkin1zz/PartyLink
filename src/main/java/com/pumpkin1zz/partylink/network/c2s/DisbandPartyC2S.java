package com.pumpkin1zz.partylink.network.c2s;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record DisbandPartyC2S() implements CustomPacketPayload {
    public static final Type<DisbandPartyC2S> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("rps", "disband"));
    public static final StreamCodec<FriendlyByteBuf, DisbandPartyC2S> CODEC =
            StreamCodec.of((b, v) -> {}, b -> new DisbandPartyC2S());

    public Type<DisbandPartyC2S> type() {
        return TYPE;
    }
}
