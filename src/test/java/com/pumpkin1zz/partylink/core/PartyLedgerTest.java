package com.pumpkin1zz.partylink.core;

import static com.pumpkin1zz.partylink.core.PartyFailure.*;

import static org.junit.jupiter.api.Assertions.*;

import com.pumpkin1zz.partylink.core.event.PartyDomainEvent.*;
import com.pumpkin1zz.partylink.core.model.*;

import org.junit.jupiter.api.Test;

import java.util.*;

class PartyLedgerTest {
    UUID a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID(), d = UUID.randomUUID();
    PartyLedger ledger = new PartyLedger(new PartyLedger.Rules(3, 60, false), List.of());

    PartyId invite(UUID target) {
        return ledger.invite(a, "A", target, "X", 0).value().partyId();
    }

    PartySnapshot join(UUID target) {
        return ledger.acceptInvite(target, "X", invite(target), 1).value();
    }

    @Test
    void solo() {
        assertEquals(NOT_IN_PARTY, ledger.leave(a, Set.of()).failure());
        var p = ledger.createParty(a, "A").value();
        assertEquals(a, p.leaderId());
        assertEquals(ALREADY_IN_PARTY, ledger.createParty(a, "A").failure());
        assertThrows(UnsupportedOperationException.class, () -> p.members().clear());
        assertEquals(new PartyDisbanded(p, false), ledger.leave(a, Set.of()).events().getLast());
        assertTrue(ledger.parties().isEmpty());
        assertTrue(ledger.findParty(a).isEmpty());
    }

    @Test
    void invitations() {
        assertEquals(CANNOT_INVITE_SELF, ledger.invite(a, "A", a, "A", 0).failure());
        assertTrue(ledger.parties().isEmpty());
        var r = ledger.invite(a, "A", b, "B", 0);
        assertInstanceOf(PartyCreated.class, r.events().getFirst());
        assertInstanceOf(InviteCreated.class, r.events().getLast());
        var id = r.value().partyId();
        assertEquals(INVITE_ALREADY_PENDING, ledger.invite(a, "A", b, "B", 59).failure());
        assertEquals(INVITE_EXPIRED_OR_MISSING, ledger.acceptInvite(b, "B", id, 60).failure());
        assertInstanceOf(InviteExpired.class, ledger.expire(60).getFirst());
        assertTrue(ledger.expire(61).isEmpty());
        assertInstanceOf(
                InviteDeclined.class, ledger.declineInvite(b, invite(b), 5).events().getFirst());
        assertEquals(INVITE_EXPIRED_OR_MISSING, ledger.declineInvite(b, id, 6).failure());
        ledger.invite(c, "C", b, "B", 0);
        join(b);
        assertTrue(ledger.pending(b, 5).isEmpty());
        assertEquals(ALREADY_IN_PARTY, ledger.acceptInvite(b, "B", id, 6).failure());
        assertEquals(TARGET_ALREADY_IN_PARTY, ledger.invite(a, "A", b, "B", 6).failure());
    }

    @Test
    void capacity() {
        var id = invite(d);
        join(b);
        assertEquals(NOT_LEADER, ledger.invite(b, "B", c, "C", 0).failure());
        join(c);
        assertEquals(PARTY_FULL, ledger.acceptInvite(d, "D", id, 2).failure());
        assertEquals(PARTY_FULL, ledger.invite(a, "A", d, "D", 2).failure());
        ledger.kick(a, b);
        assertEquals(
                3, ledger.acceptInvite(d, "D", id, 3).value().members().getLast().joinedOrder());
    }

    @Test
    void permissions() {
        join(b);
        assertEquals(NOT_LEADER, ledger.kick(b, a).failure());
        assertEquals(NOT_LEADER, ledger.transferLeader(b, a).failure());
        assertEquals(NOT_LEADER, ledger.disband(b).failure());
        assertEquals(CANNOT_KICK_SELF, ledger.kick(a, a).failure());
        assertEquals(ALREADY_LEADER, ledger.transferLeader(a, a).failure());
        assertEquals(TARGET_NOT_IN_PARTY, ledger.transferLeader(a, c).failure());
        assertEquals(TARGET_NOT_IN_PARTY, ledger.kick(a, c).failure());
        assertEquals(b, ledger.transferLeader(a, b).value().leaderId());
        assertTrue(
                ((LeaderChanged) ledger.adminTransferLeader(a).events().getFirst())
                        .forcedByAdmin());
        assertEquals(
                LeaveReason.KICKED, ((MemberLeft) ledger.kick(a, b).events().getFirst()).reason());
        assertTrue(ledger.findParty(b).isEmpty());
        var id = invite(c);
        assertTrue(((PartyDisbanded) ledger.adminDisband(id).events().getLast()).forcedByAdmin());
        assertTrue(ledger.pending(c, 1).isEmpty());
        assertEquals(PARTY_NOT_FOUND, ledger.adminDisband(id).failure());
    }

    @Test
    void succession() {
        join(b);
        join(c);
        var restored = new PartyLedger(new PartyLedger.Rules(4, 60, true), ledger.parties());
        assertTrue(restored.invite(b, "B", d, "D", 0).success());
        restored.leave(a, Set.of());
        assertEquals(b, restored.findParty(c).get().leaderId());
        ledger.leave(a, Set.of(c));
        assertEquals(c, ledger.findParty(b).get().leaderId());
        ledger.leave(b, Set.of());
        assertTrue(ledger.disband(c).success());
    }

    @Test
    void rename() {
        var p = join(b);
        assertEquals(1, ledger.updateKnownName(b, "Bee").events().size());
        assertTrue(ledger.updateKnownName(b, "Bee").events().isEmpty());
        assertEquals("Bee", ledger.findParty(a).get().members().getLast().lastKnownName());
        assertThrows(
                IllegalArgumentException.class,
                () -> new PartyLedger(new PartyLedger.Rules(3, 60, false), List.of(p, p)));
    }
}
