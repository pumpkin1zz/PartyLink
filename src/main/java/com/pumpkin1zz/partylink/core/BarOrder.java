package com.pumpkin1zz.partylink.core;

import java.util.*;
import java.util.function.Function;

public final class BarOrder {
    public record Node<K extends Comparable<K>>(K id, int tier, int order, K anchor, boolean above) {}

    public static <K extends Comparable<K>> List<K> resolve(List<Node<K>> nodes) {
        var order = Comparator.comparingInt(Node<K>::tier).thenComparingInt(Node::order).thenComparing(Node::id);
        var sorted = nodes.stream().sorted(order).toList();
        var index = new HashMap<K, Node<K>>();
        for (var node : sorted) index.put(node.id(), node);
        var parents = new HashMap<K, K>();
        for (var node : sorted) {
            if (index.containsKey(node.anchor())) parents.put(node.id(), node.anchor());
        }
        var visited = new HashSet<K>();
        for (var start : sorted) {
            var path = new LinkedHashSet<K>();
            K id = start.id();
            while (id != null && visited.add(id)) {
                path.add(id);
                id = parents.get(id);
            }
            if (path.contains(id)) {
                K cycle = id;
                K root = path.stream().dropWhile(k -> !k.equals(cycle))
                        .min(Comparator.comparing(index::get, order)).orElseThrow();
                parents.remove(root);
                System.getLogger(BarOrder.class.getName()).log(System.Logger.Level.WARNING,
                        "Breaking resource bar cycle at {0}", root);
            }
        }
        var above = new HashMap<K, List<K>>();
        var below = new HashMap<K, List<K>>();
        var roots = new ArrayList<K>();
        for (var node : sorted) {
            K parent = parents.get(node.id());
            if (parent == null) roots.add(node.id());
            else (node.above() ? above : below).computeIfAbsent(parent, k -> new ArrayList<>()).add(node.id());
        }
        record Step<K>(K id, boolean emit) {}
        var stack = new ArrayDeque<Step<K>>();
        for (K root : roots.reversed()) stack.push(new Step<>(root, false));
        var result = new ArrayList<K>();
        while (!stack.isEmpty()) {
            var step = stack.pop();
            K id = step.id();
            if (step.emit()) {
                result.add(id);
                continue;
            }
            for (K k : below.getOrDefault(id, List.of()).reversed()) stack.push(new Step<>(k, false));
            stack.push(new Step<>(id, true));
            for (K k : above.getOrDefault(id, List.of()).reversed()) stack.push(new Step<>(k, false));
        }
        return List.copyOf(result);
    }

    public static <T, K> List<T> applyOverride(List<T> items, Function<T, K> id, List<K> override) {
        if (override.isEmpty()) return items;
        var rank = new HashMap<K, Integer>();
        for (K key : override) rank.putIfAbsent(key, rank.size());
        return items.stream().sorted(Comparator.comparingInt(item -> rank.getOrDefault(id.apply(item), rank.size()))).toList();
    }
}
