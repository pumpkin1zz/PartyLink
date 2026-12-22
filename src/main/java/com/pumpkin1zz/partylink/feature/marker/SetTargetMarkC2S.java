package com.pumpkin1zz.partylink.feature.marker;

import static com.pumpkin1zz.partylink.feature.marker.MarkerWire.*;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.*;

public record SetTargetMarkC2S(Optional<TargetMark> mark, int entityId, boolean clear)
        implements CustomPacketPayload {
    public static final Type<SetTargetMarkC2S> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("rps", "marker_mark"));
    public static final StreamCodec<FriendlyByteBuf, SetTargetMarkC2S> CODEC =
            StreamCodec.ofMember(SetTargetMarkC2S::write, SetTargetMarkC2S::read);

    @Override
    public Type<SetTargetMarkC2S> type() {
        return TYPE;
    }

    void write(FriendlyByteBuf b) {
        writeSymbol(b, mark);
        b.writeInt(entityId);
        b.writeBoolean(clear);
    }

    static SetTargetMarkC2S read(FriendlyByteBuf b) {
        var m = symbol(b);
        int id = b.readInt();
        boolean clear = b.readBoolean();
        require(clear ? m.isEmpty() && id >= -1 : m.isPresent() && id >= 0);
        return new SetTargetMarkC2S(m, id, clear);
    }
}
