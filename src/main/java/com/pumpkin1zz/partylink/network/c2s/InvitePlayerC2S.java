package com.pumpkin1zz.partylink.network.c2s;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

public record InvitePlayerC2S(UUID targetId) implements CustomPacketPayload {
    public static final Type<InvitePlayerC2S> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("rps", "invite"));
    public static final StreamCodec<FriendlyByteBuf, InvitePlayerC2S> CODEC =
            StreamCodec.of(
                    (b, v) -> {
                        b.writeUUID(v.targetId);
                    },
                    b -> new InvitePlayerC2S(b.readUUID()));

    public Type<InvitePlayerC2S> type() {
        return TYPE;
    }
}
