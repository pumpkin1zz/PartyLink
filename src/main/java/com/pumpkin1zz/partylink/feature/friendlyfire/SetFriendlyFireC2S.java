package com.pumpkin1zz.partylink.feature.friendlyfire;

import com.pumpkin1zz.partylink.network.PartyWire;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetFriendlyFireC2S(boolean allowed) implements CustomPacketPayload {
    public static final Type<SetFriendlyFireC2S> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("rps", "set_friendly_fire"));
    public static final StreamCodec<FriendlyByteBuf, SetFriendlyFireC2S> CODEC =
            StreamCodec.of(
                    (b, v) -> b.writeBoolean(v.allowed()),
                    b -> new SetFriendlyFireC2S(PartyWire.flag(b)));

    public Type<SetFriendlyFireC2S> type() {
        return TYPE;
    }
}
