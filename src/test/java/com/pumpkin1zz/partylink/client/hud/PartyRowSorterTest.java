package com.pumpkin1zz.partylink.client.hud;

import static org.junit.jupiter.api.Assertions.*;

import com.pumpkin1zz.partylink.core.model.*;

import org.junit.jupiter.api.Test;

import java.util.*;

class PartyRowSorterTest {
    @Test
    void order() {
        var rows =
                java.util.stream.IntStream.range(0, 5)
                        .mapToObj(i -> new PartyMemberRecord(UUID.randomUUID(), "P" + i, i))
                        .toList();
        var me = rows.get(4).playerId();
        var leader = rows.get(3).playerId();
        var party = new PartySnapshot(new PartyId(UUID.randomUUID()), leader, rows);
        var online =
                new HashSet<>(Set.of(me, leader, rows.get(1).playerId(), rows.get(2).playerId()));
        assertEquals(
                List.of(4, 3, 1, 2, 0),
                PartyRowSorter.sort(party, me, online, true).stream()
                        .map(PartyMemberRecord::joinedOrder)
                        .toList());
        assertEquals(leader, PartyRowSorter.sort(party, me, online, false).getFirst().playerId());
        assertEquals(4, PartyRowSorter.visible(party, me, online, true, false, true).size());
        assertTrue(
                PartyRowSorter.visible(
                                new PartySnapshot(party.partyId(), me, List.of(rows.getLast())),
                                me,
                                online,
                                true,
                                false,
                                true)
                        .isEmpty());
        online.remove(leader);
        assertEquals(
                List.of(1, 2),
                PartyRowSorter.visible(party, me, online, true, false, false).stream()
                        .map(PartyMemberRecord::joinedOrder)
                        .toList());
        assertEquals(
                List.of(1, 2, 4, 3, 0),
                PartyRowSorter.sort(party, me, online, false).stream()
                        .map(PartyMemberRecord::joinedOrder)
                        .toList());
    }
}
