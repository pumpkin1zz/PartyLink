package com.pumpkin1zz.partylink.network.s2c;

import com.pumpkin1zz.partylink.network.PartyWire;
import com.pumpkin1zz.partylink.network.dto.*;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.*;

public record PartyFeedbackS2C(String translationKey, boolean error)
        implements CustomPacketPayload {
    public static final Type<PartyFeedbackS2C> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("rps", "feedback"));
    public static final StreamCodec<FriendlyByteBuf, PartyFeedbackS2C> CODEC =
            StreamCodec.of(
                    (b, v) -> {
                        b.writeUtf(v.translationKey, 96);
                        b.writeBoolean(v.error);
                    },
                    b -> new PartyFeedbackS2C(b.readUtf(96), PartyWire.flag(b)));

    public Type<PartyFeedbackS2C> type() {
        return TYPE;
    }
}
