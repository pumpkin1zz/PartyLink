package com.pumpkin1zz.partylink.server.telemetry;

import static org.junit.jupiter.api.Assertions.*;

import com.pumpkin1zz.partylink.api.telemetry.*;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import org.junit.jupiter.api.Test;

import java.util.*;

class ProviderTest {
    private PartyTelemetryTracker tracker(List<MemberResourceProvider> providers, List<MemberBadgeProvider> badges) {
        return new PartyTelemetryTracker(providers.stream().map(p -> new BarPlacement(p, null, false)).toList(),
                badges, List.of(), List.of(), new SubUnitMountTable());
    }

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
                tracker(
                        List.of(
                                second,
                                new Resource(1, 0),
                                new Resource(0, 0),
                                new Resource(2, Float.NaN),
                                new Resource(5, 20), new Resource(6, 20),
                                first),
                        List.of());
        assertEquals(
                List.of(first.id(), second.id(), new Resource(5, 20).id(), new Resource(6, 20).id()),
                tracker.bars(null).stream().map(b -> b.id()).toList());
    }

    @Test
    void emptyProvidersLeaveNoSpace() {
        var tracker = tracker(List.of(), List.of());
        assertTrue(tracker.bars(null).isEmpty());
        assertTrue(tracker.badge(null).isEmpty());
        assertTrue(
                tracker(
                                List.of(new Resource(0, 0), new Resource(1, -1)),
                                List.of(new Badge(1, null)))
                        .bars(null)
                        .isEmpty());
    }

    @Test
    void highestAvailableBadgeWins() {
        var winner = ResourceLocation.parse("test:gold");
        var tracker =
                tracker(
                        List.of(),
                        List.of(
                                new Badge(1, ResourceLocation.parse("test:bronze")),
                                new Badge(9, null),
                                new Badge(5, winner)));
        assertEquals(Optional.of(winner), tracker.badge(null));
    }

    private record Portrait(int priority, ResourceLocation sprite) implements MemberPortraitProvider {
        public ResourceLocation resolvePortrait(ServerPlayer owner) {
            return sprite;
        }
    }

    @Test
    void portraitPriorityAndAnchoredSlots() {
        var winner = ResourceLocation.parse("test:winner");
        var tracker = new PartyTelemetryTracker(List.of(
                new BarPlacement(new Resource(1, 20), PartyBarIds.ARMOR, true),
                new BarPlacement(new Resource(2, 20), PartyBarIds.HEALTH, false)),
                List.of(), List.of(new Portrait(1, PartyBarIds.HEALTH), new Portrait(2, winner), new Portrait(3, null)),
                List.of(), new SubUnitMountTable());
        assertEquals(Optional.of(winner), tracker.portrait(null));
        assertEquals(List.of(1, 3), tracker.bars(null).stream().map(b -> b.slot()).toList());
    }

    @Test
    void deathRemovesOnlyNonRevivableMountsAndFiltersPulledUnits() {
        var table = new SubUnitMountTable();
        var owner = UUID.randomUUID();
        var level = ResourceLocation.parse("test:level");
        var expired = SubUnitSnapshot.builder(UUID.randomUUID(), "Expired", level).alive(false).build();
        var waiting = SubUnitSnapshot.builder(UUID.randomUUID(), "Waiting", level).alive(false).revivable(true).build();
        var once = new ArrayDeque<>(List.of(expired));
        table.attach(owner, expired.id(), once::removeFirst);
        table.attach(owner, waiting.id(), () -> waiting);
        assertEquals(List.of(waiting), table.sample(owner));
        assertEquals(List.of(waiting), table.sample(owner));

        var tracker = new PartyTelemetryTracker(List.of(), List.of(), List.of(),
                List.of(player -> List.of(expired, waiting)), new SubUnitMountTable());
        var units = tracker.units(owner, null);
        assertEquals(1, units.size());
        assertEquals(waiting.id(), units.getFirst().id());
        assertFalse(units.getFirst().alive());
    }

    @Test
    void mountsExpireOnNullOrCollectedEntityAndSupportDetach() {
        var table = new SubUnitMountTable();
        var owner = UUID.randomUUID();
        var id = UUID.randomUUID();
        var unit = SubUnitSnapshot.builder(id, "Test", ResourceLocation.parse("test:level"))
                .bar(ResourceBarData.health(18, 20)).build();
        var samples = new LinkedList<SubUnitSnapshot>();
        samples.add(unit);
        samples.add(null);
        table.attach(owner, id, samples::removeFirst);
        assertEquals(List.of(unit), table.sample(owner));
        assertTrue(table.sample(owner).isEmpty());
        assertTrue(table.sample(owner).isEmpty());
        table.attach(owner, id, () -> unit);
        table.detach(owner, id);
        assertTrue(table.sample(owner).isEmpty());
        var weak = new java.lang.ref.WeakReference<net.minecraft.world.entity.Entity>(null);
        var mount = new SubUnitMountTable.EntityMount(null, id, weak, e -> fail("collected"));
        table.attach(owner, id, mount);
        assertTrue(table.sample(owner).isEmpty());
        assertTrue(table.sample(owner).isEmpty());
    }
}
