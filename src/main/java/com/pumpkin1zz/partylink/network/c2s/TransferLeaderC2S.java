package com.pumpkin1zz.partylink.network.c2s;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

public record TransferLeaderC2S(UUID targetId) implements CustomPacketPayload {
    public static final Type<TransferLeaderC2S> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("rps", "promote"));
    public static final StreamCodec<FriendlyByteBuf, TransferLeaderC2S> CODEC =
            StreamCodec.of(
                    (b, v) -> {
                        b.writeUUID(v.targetId);
                    },
                    b -> new TransferLeaderC2S(b.readUUID()));

    public Type<TransferLeaderC2S> type() {
        return TYPE;
    }
}
