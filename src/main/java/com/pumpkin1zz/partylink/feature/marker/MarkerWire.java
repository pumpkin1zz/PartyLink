package com.pumpkin1zz.partylink.feature.marker;

import io.netty.handler.codec.DecoderException;

import net.minecraft.network.FriendlyByteBuf;

import java.util.Optional;

/**
 * 限制枚举索引及包内集合长度，在分配集合和查找实体前拒绝非法输入。
 */
final class MarkerWire {
    static void require(boolean valid) {
        if (!valid) throw new DecoderException("Invalid party marker");
    }

    static int bounded(FriendlyByteBuf b, int max) {
        int n = b.readVarInt();
        require(n >= 0 && n <= max);
        return n;
    }

    static TargetMark mark(FriendlyByteBuf b) {
        return TargetMark.values()[bounded(b, TargetMark.values().length - 1)];
    }

    static Optional<TargetMark> symbol(FriendlyByteBuf b) {
        return b.readOptional(MarkerWire::mark);
    }

    static void writeSymbol(FriendlyByteBuf b, Optional<TargetMark> s) {
        b.writeOptional(s, (buf, m) -> buf.writeEnum(m));
    }

    static void validate(PingKind k, Optional<TargetMark> s, int id, double x, double y, double z) {
        require(Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z));
        require(k == PingKind.LOCATION ? id == -1 : id >= 0 && s.isEmpty());
    }
}
