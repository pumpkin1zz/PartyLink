package com.pumpkin1zz.partylink.feature.friendlyfire;

import com.pumpkin1zz.partylink.api.PartyApi;
import com.pumpkin1zz.partylink.config.ServerConfig;
import com.pumpkin1zz.partylink.core.PartyFailure;
import com.pumpkin1zz.partylink.core.PartyResult;
import com.pumpkin1zz.partylink.network.s2c.PartyFeedbackS2C;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.UUID;

/**
 * 每个服务端会话独占一份规则。只有队长可提交，成员身份和广播范围均来自提交时的权威视图。
 */
public record FriendlyFireRules(MinecraftServer server, FriendlyFireSavedData data) {
    public static FriendlyFireRules open(MinecraftServer server) {
        return new FriendlyFireRules(
                server,
                server.overworld()
                        .getDataStorage()
                        .computeIfAbsent(FriendlyFireSavedData.FACTORY, "rps_friendly_fire"));
    }

    public boolean allowed(UUID id) {
        return data.allowed(id, ServerConfig.defaultFriendlyFire.get());
    }

    void sync(UUID member, boolean allowed) {
        var player = server.getPlayerList().getPlayer(member);
        if (player != null) {
            PacketDistributor.sendToPlayer(player, new SyncFriendlyFireS2C(allowed));
        }
    }

    static String feedback(boolean allowed) {
        return "rps.done.friendlyfire." + (allowed ? "on" : "off");
    }

    public PartyResult<Boolean> setFriendlyFire(ServerPlayer operator, boolean allowed) {
        var party = PartyApi.findParty(server, operator.getUUID());
        if (party.isEmpty()) {
            return PartyResult.fail(PartyFailure.NOT_IN_PARTY);
        }
        var p = party.get();
        if (!p.leaderId().equals(operator.getUUID())) {
            return PartyResult.fail(PartyFailure.NOT_LEADER);
        }
        data.set(p.partyId().value(), allowed);
        for (var member : p.members()) {
            var player = server.getPlayerList().getPlayer(member.playerId());
            if (player != null) {
                PacketDistributor.sendToPlayer(player, new SyncFriendlyFireS2C(allowed));
                if (!member.playerId().equals(operator.getUUID())) {
                    PacketDistributor.sendToPlayer(
                            player, new PartyFeedbackS2C(feedback(allowed), false));
                }
            }
        }
        return PartyResult.ok(allowed);
    }
}
