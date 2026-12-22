package com.pumpkin1zz.partylink.feature.friendlyfire;

import com.pumpkin1zz.partylink.api.view.PartyView;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * 双方归一为玩家身份后再查队伍。无人归属、同一主人和药水保持原版交互。
 */
final class FriendlyFirePolicy {
    static boolean blocks(
            UUID attacker,
            UUID victim,
            Function<UUID, Optional<PartyView>> find,
            Predicate<UUID> allowed) {
        if (attacker == null || victim == null || attacker.equals(victim)) {
            return false;
        }
        return find.apply(attacker)
                .filter(
                        p ->
                                !allowed.test(p.partyId().value())
                                        && p.members().stream()
                                                .anyMatch(m -> m.playerId().equals(victim)))
                .isPresent();
    }

    static boolean bypass(boolean thrownPotion, boolean areaCloud) {
        return thrownPotion || areaCloud;
    }
}
