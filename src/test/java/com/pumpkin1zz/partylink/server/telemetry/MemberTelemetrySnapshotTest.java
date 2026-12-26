package com.pumpkin1zz.partylink.server.telemetry;

import static org.junit.jupiter.api.Assertions.*;

import com.pumpkin1zz.partylink.network.PartyWire;
import com.pumpkin1zz.partylink.network.dto.TelemetryDto.*;
import com.pumpkin1zz.partylink.network.dto.TelemetryDto;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import org.junit.jupiter.api.Test;

import java.util.*;

class MemberTelemetrySnapshotTest {
    private final UUID id = UUID.randomUUID();

    private MemberTelemetrySnapshot sample(int tick, float hp, int x, int ticks) {
        return sample(tick, hp, x, ticks, 20, 0);
    }

    private MemberTelemetrySnapshot sample(
            int tick, float hp, int x, int ticks, int food, int armor) {
        var effect =
                new TelemetryDto.Effect(ResourceLocation.parse("minecraft:speed"), 0, ticks, false);
        return new MemberTelemetrySnapshot(
                new TelemetryDto(
                        id,
                        hp,
                        20,
                        0,
                        true,
                        food,
                        armor,
                        ResourceLocation.parse("minecraft:overworld"),
                        x,
                        64,
                        0,
                        List.of(effect),
                        List.of(),
                        Optional.empty(), Optional.empty(), List.of()),
                tick);
    }

    @Test
    void foodAndArmor() {
        var sent = sample(0, 15, 0, 200);
        assertTrue(sample(4, 15, 0, 196, 19, 0).dirty(sent));
        assertTrue(sample(4, 15, 0, 196, 20, 30).dirty(sent));
        for (int[] limits :
                List.of(
                        new int[] {-1, 35, 0, 30},
                        new int[] {22, -2, 20, 0},
                        new int[] {18, 15, 18, 15})) {
            var buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            try {
                buf.writeVarInt(1);
                com.pumpkin1zz.partylink.network.PartyWire.writeTelemetry(
                        buf, sample(0, 15, 0, 200, limits[0], limits[1]).data());
                var dto = com.pumpkin1zz.partylink.network.PartyWire.telemetries(buf).getFirst();
                assertEquals(limits[2], dto.food());
                assertEquals(limits[3], dto.armor());
                assertEquals(0, buf.readableBytes());
            } finally {
                buf.release();
            }
        }
    }

    @Test
    void naturalCountdownDoesNotResend() {
        var sent = sample(0, 15, 0, 200);
        assertFalse(sample(4, 15.02f, 2, 196).dirty(sent));
        assertTrue(sample(8, 15.06f, 2, 192).dirty(sent));
        assertTrue(sample(8, 15, 3, 192).dirty(sent));
        assertTrue(sample(8, 15, 0, 400).dirty(sent));
        assertTrue(sample(4, 20, 0, 196).dirty(sample(0, 19.99f, 0, 200)));
    }

    private MemberTelemetrySnapshot extended(int tick, int ticks, float hp, boolean alive, int count) {
        var sprite = ResourceLocation.parse("test:icon");
        var bars = new ArrayList<Bar>();
        for (int i = 0; i < 5; i++) bars.add(new Bar(ResourceLocation.parse("test:b"+i), 12, 20, 0xabcdef, i));
        var unitBars = new ArrayList<>(bars);
        unitBars.set(0, new Bar(ResourceLocation.parse("rps:health"), hp, 20, 0xff0000, 0));
        var unit = new SubUnit(id, "守卫", alive, sprite, Optional.of(new EntityAvatar(321, sprite)),
                Optional.of(sprite), Optional.empty(), List.of(new Effect(sprite, 0, ticks, true)), unitBars);
        return new MemberTelemetrySnapshot(new TelemetryDto(id, 20, 20, 0, true, 15, 7, sprite,
                0, 0, 0, List.of(), bars, Optional.empty(), Optional.of(sprite), Collections.nCopies(count, unit)), tick);
    }

    @Test
    void wireRoundTripAndRejectDuplicateOrHugeCounts() {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            var data = extended(0, 200, 12, true, 1).data();
            buf.writeVarInt(1);
            PartyWire.writeTelemetry(buf, data);
            assertEquals(List.of(data), PartyWire.telemetries(buf));
            assertEquals(0, buf.readableBytes());
            buf.clear();
            buf.writeVarInt(1);
            PartyWire.writeTelemetry(buf, extended(0, 200, 12, true, 2).data());
            assertThrows(DecoderException.class, () -> PartyWire.telemetries(buf));
            for (int tail : List.of(1, 4)) {
                buf.clear();
                buf.writeVarInt(1);
                PartyWire.writeTelemetry(buf, sample(0, 15, 0, 200).data());
                buf.writerIndex(buf.writerIndex() - tail);
                buf.writeVarInt(Integer.MAX_VALUE);
                assertThrows(DecoderException.class, () -> PartyWire.telemetries(buf));
            }
        } finally {
            buf.release();
        }
    }

    @Test
    void unitCountdownAndDirtyState() {
        var sent = extended(0, 200, 12, true, 1);
        assertFalse(extended(4, 196, 12.02f, true, 1).dirty(sent));
        assertTrue(extended(4, 180, 12, true, 1).dirty(sent));
        assertTrue(extended(4, 196, 11, true, 1).dirty(sent));
        assertTrue(extended(4, 196, 12, false, 1).dirty(sent));
        assertTrue(extended(4, 196, 12, true, 0).dirty(sent));
    }
}
