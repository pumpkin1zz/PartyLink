package com.pumpkin1zz.partylink.feature.marker;

import static org.junit.jupiter.api.Assertions.*;

import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

import org.junit.jupiter.api.Test;

import java.util.*;

class MarkerWireTest {
    private <T> T roundTrip(StreamCodec<FriendlyByteBuf, T> codec, T packet) {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            codec.encode(buf, packet);
            var copy = codec.decode(buf);
            assertFalse(buf.isReadable());
            return copy;
        } finally {
            buf.release();
        }
    }

    @Test
    void roundTrip() {
        var ping =
                new SendPingC2S(
                        PingKind.LOCATION,
                        Optional.of(TargetMark.STAR),
                        -1,
                        12,
                        34.15,
                        56,
                        new BlockPos(12, 33, 56));
        assertEquals(ping, roundTrip(SendPingC2S.CODEC, ping));
        var mark = new SetTargetMarkC2S(Optional.of(TargetMark.STOP), 12, false);
        assertEquals(mark, roundTrip(SetTargetMarkC2S.CODEC, mark));
        var board = new MarkerBoard();
        var target = new MarkerBoard.Target("minecraft:overworld", 12, UUID.randomUUID());
        var owner = UUID.randomUUID();
        board.toggle(TargetMark.THREE, target, owner);
        board.ping(
                UUID.randomUUID(),
                new MarkerBoard.Label("小灰", false),
                Optional.empty(),
                target,
                1,
                2,
                3,
                100);
        var packet = SyncMarkersS2C.snapshot(board, 400);
        assertEquals(owner, packet.marks().getFirst().ownerId());
        assertEquals(5700, packet.pings().getFirst().remaining());
        assertEquals(packet, roundTrip(SyncMarkersS2C.CODEC, packet));
    }

    @Test
    void rejectsMalformedRequests() {
        assertThrows(
                DecoderException.class,
                () ->
                        roundTrip(
                                SendPingC2S.CODEC,
                                new SendPingC2S(
                                        PingKind.LOCATION,
                                        Optional.empty(),
                                        -1,
                                        Double.NaN,
                                        0,
                                        0,
                                        BlockPos.ZERO)));
        assertThrows(
                DecoderException.class,
                () ->
                        roundTrip(
                                SetTargetMarkC2S.CODEC,
                                new SetTargetMarkC2S(Optional.empty(), -1, false)));
        var mark =
                new SyncMarkersS2C.MarkDto(
                        TargetMark.ONE,
                        UUID.randomUUID(),
                        "minecraft:overworld",
                        12,
                        UUID.randomUUID());
        assertThrows(
                DecoderException.class,
                () ->
                        roundTrip(
                                SyncMarkersS2C.CODEC,
                                new SyncMarkersS2C(Collections.nCopies(6, mark), List.of())));
    }
}
