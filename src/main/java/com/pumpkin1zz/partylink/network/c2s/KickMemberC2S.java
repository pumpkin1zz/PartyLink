package com.pumpkin1zz.partylink.network.c2s;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

public record KickMemberC2S(UUID targetId) implements CustomPacketPayload {
    public static final Type<KickMemberC2S> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("rps", "kick"));
    public static final StreamCodec<FriendlyByteBuf, KickMemberC2S> CODEC =
            StreamCodec.of(
                    (b, v) -> {
                        b.writeUUID(v.targetId);
                    },
                    b -> new KickMemberC2S(b.readUUID()));

    public Type<KickMemberC2S> type() {
        return TYPE;
    }
}
