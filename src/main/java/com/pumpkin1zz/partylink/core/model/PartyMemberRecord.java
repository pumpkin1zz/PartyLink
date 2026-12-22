package com.pumpkin1zz.partylink.core.model;

import java.util.*;

public record PartyMemberRecord(UUID playerId, String lastKnownName, int joinedOrder) {}
