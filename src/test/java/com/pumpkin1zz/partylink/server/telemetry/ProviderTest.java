package com.pumpkin1zz.partylink.server.telemetry;

import static org.junit.jupiter.api.Assertions.*;

import com.pumpkin1zz.partylink.api.telemetry.*;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import org.junit.jupiter.api.Test;

import java.util.*;

class ProviderTest {
    private record Resource(int displayOrder, float maximum) implements MemberResourceProvider {
        public ResourceLocation id() {
            return ResourceLocation.parse("test:bar_" + displayOrder);
        }

        public ResourceBarData sample(ServerPlayer player) {
            return displayOrder == 0
                    ? null
                    : new ResourceBarData(id(), 1, maximum, 0xffffff, displayOrder);
        }
    }

    private record Badge(int priority, ResourceLocation sprite) implements MemberBadgeProvider {
        public ResourceLocation resolveBadgeSprite(ServerPlayer player) {
            return sprite;
        }
    }

    @Test
    void invalidSlotsDoNotConsumeCapacity() {
        var first = new Resource(3, 10);
        var second = new Resource(4, 20);
        var tracker =
                new PartyTelemetryTracker(
                        List.of(
                                second,
                                new Resource(1, 0),
                                new Resource(0, 0),
                                new Resource(2, Float.NaN),
                                new Resource(5, 20),
                                first),
                        List.of());
        assertEquals(
                List.of(first.id(), second.id()),
                tracker.bars(null).stream().map(b -> b.id()).toList());
    }

    @Test
    void emptyProvidersLeaveNoSpace() {
        var tracker = new PartyTelemetryTracker(List.of(), List.of());
        assertTrue(tracker.bars(null).isEmpty());
        assertTrue(tracker.badge(null).isEmpty());
        assertTrue(
                new PartyTelemetryTracker(
                                List.of(new Resource(0, 0), new Resource(1, -1)),
                                List.of(new Badge(1, null)))
                        .bars(null)
                        .isEmpty());
    }

    @Test
    void highestAvailableBadgeWins() {
        var winner = ResourceLocation.parse("test:gold");
        var tracker =
                new PartyTelemetryTracker(
                        List.of(),
                        List.of(
                                new Badge(1, ResourceLocation.parse("test:bronze")),
                                new Badge(9, null),
                                new Badge(5, winner)));
        assertEquals(Optional.of(winner), tracker.badge(null));
    }
}
