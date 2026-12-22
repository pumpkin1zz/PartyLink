package com.pumpkin1zz.partylink.feature.marker;

import static com.pumpkin1zz.partylink.feature.marker.MarkerWire.*;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.*;

public record SendPingC2S(
        PingKind kind,
        Optional<TargetMark> symbol,
        int entityId,
        double x,
        double y,
        double z,
        BlockPos block)
        implements CustomPacketPayload {
    public static final Type<SendPingC2S> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("rps", "marker_ping"));
    public static final StreamCodec<FriendlyByteBuf, SendPingC2S> CODEC =
            StreamCodec.ofMember(SendPingC2S::write, SendPingC2S::read);

    @Override
    public Type<SendPingC2S> type() {
        return TYPE;
    }

    void write(FriendlyByteBuf b) {
        b.writeEnum(kind);
        writeSymbol(b, symbol);
        b.writeInt(entityId);
        b.writeDouble(x);
        b.writeDouble(y);
        b.writeDouble(z);
        if (kind == PingKind.LOCATION) b.writeBlockPos(block);
    }

    static SendPingC2S read(FriendlyByteBuf b) {
        var k = PingKind.values()[bounded(b, PingKind.values().length - 1)];
        var s = MarkerWire.symbol(b);
        int id = b.readInt();
        double x = b.readDouble(), y = b.readDouble(), z = b.readDouble();
        validate(k, s, id, x, y, z);
        return new SendPingC2S(k, s, id, x, y, z, k == PingKind.LOCATION ? b.readBlockPos() : null);
    }
}
