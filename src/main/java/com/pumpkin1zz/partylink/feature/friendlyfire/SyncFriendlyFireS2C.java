package com.pumpkin1zz.partylink.feature.friendlyfire;

import com.pumpkin1zz.partylink.network.PartyWire;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SyncFriendlyFireS2C(boolean allowed) implements CustomPacketPayload {
    public static final Type<SyncFriendlyFireS2C> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("rps", "sync_friendly_fire"));
    public static final StreamCodec<FriendlyByteBuf, SyncFriendlyFireS2C> CODEC =
            StreamCodec.of(
                    (b, v) -> b.writeBoolean(v.allowed()),
                    b -> new SyncFriendlyFireS2C(PartyWire.flag(b)));

    public Type<SyncFriendlyFireS2C> type() {
        return TYPE;
    }
}
