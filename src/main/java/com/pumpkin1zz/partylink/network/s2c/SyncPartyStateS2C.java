package com.pumpkin1zz.partylink.network.s2c;

import com.pumpkin1zz.partylink.core.model.PartySnapshot;
import com.pumpkin1zz.partylink.network.PartyWire;
import com.pumpkin1zz.partylink.network.dto.*;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.*;

public record SyncPartyStateS2C(
        Optional<PartySnapshot> party,
        List<TelemetryDto> initial,
        int capacity,
        boolean memberInvites)
        implements CustomPacketPayload {
    public static final Type<SyncPartyStateS2C> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("rps", "state"));
    public static final StreamCodec<FriendlyByteBuf, SyncPartyStateS2C> CODEC =
            StreamCodec.of(
                    (b, v) -> {
                        b.writeOptional(v.party, PartyWire::writeParty);
                        b.writeCollection(v.initial, PartyWire::writeTelemetry);
                        b.writeVarInt(v.capacity);
                        b.writeBoolean(v.memberInvites);
                    },
                    b ->
                            new SyncPartyStateS2C(
                                    PartyWire.flag(b)
                                            ? Optional.of(PartyWire.readParty(b))
                                            : Optional.empty(),
                                    PartyWire.telemetries(b),
                                    PartyWire.range(b, 2, 16),
                                    PartyWire.flag(b)));

    public Type<SyncPartyStateS2C> type() {
        return TYPE;
    }
}
