package com.pumpkin1zz.partylink.network.c2s;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record LeavePartyC2S() implements CustomPacketPayload {
    public static final Type<LeavePartyC2S> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("rps", "leave"));
    public static final StreamCodec<FriendlyByteBuf, LeavePartyC2S> CODEC =
            StreamCodec.of((b, v) -> {}, b -> new LeavePartyC2S());

    public Type<LeavePartyC2S> type() {
        return TYPE;
    }
}
