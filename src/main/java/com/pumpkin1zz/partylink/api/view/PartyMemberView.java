package com.pumpkin1zz.partylink.api.view;

import java.util.UUID;

public record PartyMemberView(UUID playerId, String lastKnownName, int joinedOrder) {}
