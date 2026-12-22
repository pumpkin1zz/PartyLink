package com.pumpkin1zz.partylink.server.telemetry;

import static org.junit.jupiter.api.Assertions.*;

import com.pumpkin1zz.partylink.network.dto.TelemetryDto;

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
                        Optional.empty()),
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
}
