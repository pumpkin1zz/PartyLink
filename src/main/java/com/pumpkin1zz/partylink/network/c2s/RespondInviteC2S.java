package com.pumpkin1zz.partylink.network.c2s;

import com.pumpkin1zz.partylink.network.PartyWire;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

public record RespondInviteC2S(UUID partyId, boolean accept) implements CustomPacketPayload {
    public static final Type<RespondInviteC2S> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("rps", "respond"));
    public static final StreamCodec<FriendlyByteBuf, RespondInviteC2S> CODEC =
            StreamCodec.of(
                    (b, v) -> {
                        b.writeUUID(v.partyId);
                        b.writeBoolean(v.accept);
                    },
                    b -> new RespondInviteC2S(b.readUUID(), PartyWire.flag(b)));

    public Type<RespondInviteC2S> type() {
        return TYPE;
    }
}
