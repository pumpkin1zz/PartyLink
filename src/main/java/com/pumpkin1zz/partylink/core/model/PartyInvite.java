package com.pumpkin1zz.partylink.core.model;

import java.util.*;

public record PartyInvite(PartyId partyId, UUID inviterId, UUID targetId, long expiresAtMillis) {
    public static final int MAX_PENDING = 64;
}
