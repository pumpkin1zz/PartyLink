package com.pumpkin1zz.partylink.network.s2c;

import com.pumpkin1zz.partylink.core.model.PartyInvite;
import com.pumpkin1zz.partylink.network.PartyWire;
import com.pumpkin1zz.partylink.network.dto.*;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.*;

public record SyncPendingInvitesS2C(List<InviteDto> invites) implements CustomPacketPayload {
    public static final Type<SyncPendingInvitesS2C> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("rps", "invites"));
    public static final StreamCodec<FriendlyByteBuf, SyncPendingInvitesS2C> CODEC =
            StreamCodec.of(
                    (b, v) -> {
                        b.writeCollection(v.invites, PartyWire::writeInvite);
                    },
                    b ->
                            new SyncPendingInvitesS2C(
                                    PartyWire.list(
                                            b, PartyInvite.MAX_PENDING, PartyWire::readInvite)));

    public Type<SyncPendingInvitesS2C> type() {
        return TYPE;
    }
}
