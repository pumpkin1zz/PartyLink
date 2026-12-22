package com.pumpkin1zz.partylink.network.dto;

import com.pumpkin1zz.partylink.core.model.PartyId;

public record InviteDto(PartyId id, String leader, long remainingMillis) {}
