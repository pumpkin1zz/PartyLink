package com.pumpkin1zz.partylink.core;

public enum PartyFailure {
    // 已在队伍中
    ALREADY_IN_PARTY,
    // 不能邀请自己
    CANNOT_INVITE_SELF,
    // 对方已有队伍
    TARGET_ALREADY_IN_PARTY,
    // 队伍已满
    PARTY_FULL,
    // 已发送邀请
    INVITE_ALREADY_PENDING,
    // 邀请已失效或不存在
    INVITE_EXPIRED_OR_MISSING,
    // 当前未加入队伍
    NOT_IN_PARTY,
    // 需要队长权限
    NOT_LEADER,
    // 不能移出自己
    CANNOT_KICK_SELF,
    // 未找到该队员
    TARGET_NOT_IN_PARTY,
    // 已是队长
    ALREADY_LEADER,
    // 队伍不存在
    PARTY_NOT_FOUND,
    // 对方不在线
    TARGET_OFFLINE,
    // 请指定队长名称
    SPECIFY_LEADER,
    // 对方待处理邀请已满
    TOO_MANY_INVITES
}
