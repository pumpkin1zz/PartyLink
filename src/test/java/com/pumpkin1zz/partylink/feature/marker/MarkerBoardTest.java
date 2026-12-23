package com.pumpkin1zz.partylink.feature.marker;

import static com.pumpkin1zz.partylink.feature.marker.TargetMark.*;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import java.util.*;

class MarkerBoardTest {
    private final MarkerBoard board = new MarkerBoard();
    private final UUID me = UUID.randomUUID(), other = UUID.randomUUID();
    private final MarkerBoard.Target a = new MarkerBoard.Target("world", 1, UUID.randomUUID()),
            b = new MarkerBoard.Target("world", 2, UUID.randomUUID()),
            ground = new MarkerBoard.Target("world", -1, null);

    @Test
    void transferReplaceCancel() {
        board.toggle(ONE, a, me);
        board.toggle(ONE, b, me);
        assertEquals(List.of(new MarkerBoard.EntityMarkEntry(ONE, b, me)), board.marks());
        board.toggle(STOP, b, me);
        assertEquals(List.of(new MarkerBoard.EntityMarkEntry(STOP, b, me)), board.marks());
        board.toggle(STOP, b, me);
        assertTrue(board.empty());
    }

    @Test
    void crossOwnerCancelAndReplace() {
        board.toggle(ONE, a, me);
        board.toggle(ONE, a, other);
        assertTrue(board.empty());
        board.toggle(ONE, a, me);
        board.toggle(TWO, a, other);
        assertEquals(List.of(new MarkerBoard.EntityMarkEntry(TWO, a, other)), board.marks());
    }

    @Test
    void clearOneOrAll() {
        board.toggle(TWO, a, me);
        board.toggle(THREE, b, other);
        send(me, ground, 0);
        send(other, ground, 0);
        board.clear(me, 1);
        assertEquals(b, board.marks().getFirst().target());
        assertEquals(2, board.pings().size());
        board.clear(me, 1);
        assertTrue(board.marks().isEmpty());
        assertEquals(other, board.pings().getFirst().senderId());
        board.toggle(STAR, b, me);
        board.clear(other, -1);
        assertTrue(board.empty());
    }

    private boolean send(UUID id, MarkerBoard.Target t, long now) {
        return board.ping(
                id,
                new MarkerBoard.Label(
                        t == ground ? "block.minecraft.grass_block" : "entity.minecraft.creeper",
                        true),
                t == ground ? Optional.of(STAR) : Optional.empty(),
                t,
                1,
                2,
                3,
                now);
    }

    @Test
    void cooldownAndExpiry() {
        assertTrue(send(me, ground, 0));
        assertFalse(send(me, a, 799));
        assertEquals(Optional.of(STAR), board.pings().getFirst().symbol());
        assertTrue(send(me, a, 800));
        assertEquals(
                new MarkerBoard.Label("entity.minecraft.creeper", true),
                board.pings().getFirst().label());
        assertEquals(1, board.pings().size());
        assertEquals(PingKind.TARGET, board.pings().getFirst().kind());
        assertFalse(board.prune(6799, t -> false));
        assertTrue(board.prune(6800, t -> false));
        assertTrue(board.empty());
    }

    @Test
    void clearingCannotBypassCooldown() {
        assertTrue(send(me, ground, 0));
        board.clear(me, -1);
        assertFalse(send(me, a, 799));
        assertTrue(send(me, a, 800));
        board.prune(820, a::equals);
        assertFalse(send(me, ground, 900));
        assertTrue(send(me, ground, 1600));
    }

    @Test
    void lifecycle() {
        send(me, a, 0);
        send(other, ground, 0);
        board.toggle(ONE, a, me);
        board.toggle(TWO, b, other);
        assertTrue(board.prune(100, a::equals));
        assertEquals(1, board.marks().size());
        assertEquals(1, board.pings().size());
        board.leave(other);
        assertTrue(board.pings().isEmpty());
        assertTrue(send(me, ground, 800));
        board.disband();
        assertTrue(board.empty());
    }
}
