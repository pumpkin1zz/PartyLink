package com.pumpkin1zz.partylink.network.s2c;

import com.pumpkin1zz.partylink.network.PartyWire;
import com.pumpkin1zz.partylink.network.dto.*;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.*;

public record SyncTelemetryDeltaS2C(List<TelemetryDto> deltas) implements CustomPacketPayload {
    public static final Type<SyncTelemetryDeltaS2C> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("rps", "delta"));
    public static final StreamCodec<FriendlyByteBuf, SyncTelemetryDeltaS2C> CODEC =
            StreamCodec.of(
                    (b, v) -> {
                        b.writeCollection(v.deltas, PartyWire::writeTelemetry);
                    },
                    b -> new SyncTelemetryDeltaS2C(PartyWire.telemetries(b)));

    public Type<SyncTelemetryDeltaS2C> type() {
        return TYPE;
    }
}
