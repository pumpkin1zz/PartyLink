package com.pumpkin1zz.partylink.api.view;

import com.pumpkin1zz.partylink.core.model.*;

import java.util.*;

public record PartyView(PartyId partyId, UUID leaderId, List<PartyMemberView> members) {
    public PartyView {
        members = List.copyOf(members);
    }

    public static PartyView of(PartySnapshot party) {
        return new PartyView(
                party.partyId(),
                party.leaderId(),
                party.members().stream()
                        .map(
                                m ->
                                        new PartyMemberView(
                                                m.playerId(), m.lastKnownName(), m.joinedOrder()))
                        .toList());
    }
}
