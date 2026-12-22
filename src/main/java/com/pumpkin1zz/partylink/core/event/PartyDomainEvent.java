package com.pumpkin1zz.partylink.core.event;

import com.pumpkin1zz.partylink.core.model.*;

import java.util.UUID;

/**
 * 领域事件只携带不可变值。邀请事件单独归类，便于服务端区分临时变更与需要存盘的操作。
 */
public sealed interface PartyDomainEvent {
    enum LeaveReason {
        // 主动退出
        VOLUNTARY,
        // 被队长移出
        KICKED,
        // 队伍解散
        DISBANDED
    }

    record PartyCreated(PartySnapshot party) implements PartyDomainEvent {}

    sealed interface Invitation extends PartyDomainEvent {
        PartyInvite invite();
    }

    record InviteCreated(PartyInvite invite) implements Invitation {}

    record InviteDeclined(PartyInvite invite) implements Invitation {}

    record InviteExpired(PartyInvite invite) implements Invitation {}

    record MemberJoined(PartySnapshot party, UUID memberId) implements PartyDomainEvent {}

    record MemberLeft(PartyId partyId, UUID memberId, LeaveReason reason)
            implements PartyDomainEvent {}

    record LeaderChanged(
            PartySnapshot party, UUID previousLeaderId, UUID newLeaderId, boolean forcedByAdmin)
            implements PartyDomainEvent {}

    record MemberNameUpdated(
            PartySnapshot party, UUID memberId, String previousName, String newName)
            implements PartyDomainEvent {}

    record PartyDisbanded(PartySnapshot finalParty, boolean forcedByAdmin)
            implements PartyDomainEvent {}
}
