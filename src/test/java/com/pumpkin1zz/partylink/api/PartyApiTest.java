package com.pumpkin1zz.partylink.api;

import static org.junit.jupiter.api.Assertions.*;

import com.pumpkin1zz.partylink.api.event.PartyEvents;
import com.pumpkin1zz.partylink.api.telemetry.*;
import com.pumpkin1zz.partylink.api.view.PartyView;
import com.pumpkin1zz.partylink.core.event.PartyDomainEvent;
import com.pumpkin1zz.partylink.core.model.*;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import org.junit.jupiter.api.Test;

import java.util.*;

class PartyApiTest {
    @Test
    void registrationReturnsImmutableSnapshots() {
        var before = PartyApi.resources();
        var resource =
                new MemberResourceProvider() {
                    public ResourceLocation id() {
                        return ResourceLocation.parse("test:mana");
                    }

                    public int displayOrder() {
                        return 3;
                    }

                    public ResourceBarData sample(ServerPlayer player) {
                        return null;
                    }
                };
        var badge =
                new MemberBadgeProvider() {
                    public int priority() {
                        return 10;
                    }

                    public ResourceLocation resolveBadgeSprite(ServerPlayer player) {
                        return null;
                    }
                };
        PartyApi.registerResourceProvider(resource);
        PartyApi.registerBadgeProvider(badge);
        PartyApi.registerResourceAbove(PartyBarIds.HEALTH, resource);
        PartyApi.registerResourceBelow(PartyBarIds.SHIELD, resource);
        assertTrue(PartyApi.placements().contains(new BarPlacement(resource, PartyBarIds.HEALTH, true)));
        assertTrue(PartyApi.placements().contains(new BarPlacement(resource, PartyBarIds.SHIELD, false)));
        SubUnitProvider units = owner -> List.of();
        PartyApi.registerSubUnitProvider(units);
        assertTrue(PartyApi.unitProviders().contains(units));
        var portrait = new MemberPortraitProvider() {
            public int priority() {
                return 1;
            }
            public ResourceLocation resolvePortrait(ServerPlayer owner) {
                return null;
            }
        };
        PartyApi.registerPortraitProvider(portrait);
        assertTrue(PartyApi.portraits().contains(portrait));
        assertFalse(before.contains(resource));
        assertTrue(PartyApi.resources().contains(resource));
        assertTrue(PartyApi.badges().contains(badge));
        assertThrows(UnsupportedOperationException.class, () -> PartyApi.resources().clear());
        assertThrows(UnsupportedOperationException.class, () -> PartyApi.badges().clear());
    }

    @Test
    void publishedEventsRetainImmutableSnapshot() {
        var leader = UUID.randomUUID();
        var members = new ArrayList<>(List.of(new PartyMemberRecord(leader, "Dev", 0)));
        var snapshot = new PartySnapshot(new PartyId(UUID.randomUUID()), leader, members);
        var created = new PartyEvents.Created(null, new PartyDomainEvent.PartyCreated(snapshot));
        var view = PartyView.of(created.change().party());
        members.clear();
        assertEquals(snapshot.partyId(), view.partyId());
        assertEquals(leader, view.leaderId());
        assertEquals("Dev", view.members().getFirst().lastKnownName());
        assertThrows(UnsupportedOperationException.class, () -> view.members().clear());
        var closed =
                new PartyEvents.Disbanded(
                        null, new PartyDomainEvent.PartyDisbanded(snapshot, true));
        assertTrue(closed.change().forcedByAdmin());
        assertSame(snapshot, closed.change().finalParty());
    }
}
