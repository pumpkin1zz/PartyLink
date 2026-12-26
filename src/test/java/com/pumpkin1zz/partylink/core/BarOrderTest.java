package com.pumpkin1zz.partylink.core;

import static org.junit.jupiter.api.Assertions.*;

import com.pumpkin1zz.partylink.core.BarOrder.Node;

import org.junit.jupiter.api.Test;

import java.util.*;

class BarOrderTest {
    @Test
    void fallbackAndMissingAnchor() {
        var nodes = List.of(new Node<>("z", 1, 3, null, false), new Node<>("a", 1, 3, "missing", true),
                new Node<>("health", 0, 0, null, false), new Node<>("c", 1, 1, null, false));
        assertEquals(List.of("health", "c", "a", "z"), BarOrder.resolve(nodes));
    }

    @Test
    void childrenAndNestedAnchors() {
        var nodes = List.of(new Node<>("health", 0, 0, null, false), new Node<>("shield", 0, 1, null, false),
                new Node<>("p", 1, 0, "health", true), new Node<>("q", 1, 0, "health", true),
                new Node<>("c", 1, 2, "health", false), new Node<>("a", 1, 1, "health", false),
                new Node<>("b", 1, 1, "c", true));
        var expected = List.of("p", "q", "health", "a", "b", "c", "shield");
        assertEquals(expected, BarOrder.resolve(nodes));
        assertEquals(expected, BarOrder.resolve(nodes.reversed()));
    }

    @Test
    void deepInsertionDoesNotDependOnStackOrPrioritySpace() {
        var nodes = new ArrayList<Node<Integer>>();
        for (int i = 0; i < 20000; i++) nodes.add(new Node<>(i, 1, 0, i-1, false));
        assertEquals(19999, BarOrder.resolve(nodes).getLast());
    }

    @Test
    void cycleBreaksAtSmallestMemberEvenWithEarlierDescendant() {
        var nodes = List.of(new Node<>("a", 1, 0, "z", false), new Node<>("z", 1, 2, "b", false),
                new Node<>("b", 1, 1, "z", false), new Node<>("x", 1, 3, "x", true));
        assertEquals(List.of("b", "z", "a", "x"), BarOrder.resolve(nodes));
        assertEquals(BarOrder.resolve(nodes), BarOrder.resolve(nodes.reversed()));
    }

    @Test
    void overrideKeepsUnmentionedOrder() {
        var base = List.of("hp", "mana", "shield", "armor");
        assertEquals(List.of("armor", "mana", "hp", "shield"),
                BarOrder.applyOverride(base, s -> s, List.of("armor", "absent", "mana", "armor")));
        assertEquals(base, BarOrder.applyOverride(base, s -> s, List.of()));
    }
}
