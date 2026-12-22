package com.pumpkin1zz.partylink.core.model;

import java.util.*;

public record PartySnapshot(PartyId partyId, UUID leaderId, List<PartyMemberRecord> members) {
    public PartySnapshot {
        members = List.copyOf(members);
    }

    public String leaderName() {
        return members.stream()
                .filter(m -> m.playerId().equals(leaderId))
                .findFirst()
                .orElseThrow()
                .lastKnownName();
    }
}
