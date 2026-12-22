package com.pumpkin1zz.partylink.client.hud;

import com.pumpkin1zz.partylink.core.model.*;

import java.util.*;

/**
 * 先应用自己置顶偏好，再按在线状态、队长身份和入队顺序排序，避免遥测数值波动改变行序。
 */
public final class PartyRowSorter {
    public static List<PartyMemberRecord> sort(
            PartySnapshot p, UUID self, Set<UUID> online, boolean selfFirst) {
        return visible(p, self, online, selfFirst, true, true);
    }

    public static List<PartyMemberRecord> visible(
            PartySnapshot p,
            UUID self,
            Set<UUID> online,
            boolean selfFirst,
            boolean showSelf,
            boolean showOffline) {
        return p.members().stream()
                .filter(m -> showSelf || !m.playerId().equals(self))
                .filter(m -> showOffline || online.contains(m.playerId()))
                .sorted(
                        Comparator.comparing(
                                        (PartyMemberRecord m) ->
                                                selfFirst && !m.playerId().equals(self))
                                .thenComparing(m -> !online.contains(m.playerId()))
                                .thenComparing(m -> !m.playerId().equals(p.leaderId()))
                                .thenComparingInt(PartyMemberRecord::joinedOrder))
                .toList();
    }
}
