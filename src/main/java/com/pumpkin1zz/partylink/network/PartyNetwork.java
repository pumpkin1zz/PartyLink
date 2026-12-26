package com.pumpkin1zz.partylink.network;

import com.pumpkin1zz.partylink.network.c2s.*;
import com.pumpkin1zz.partylink.network.s2c.*;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.UUID;

/**
 * 公共端只知道载荷契约。客户端入口安装接收器，专服不加载任何客户端类。
 */
public final class PartyNetwork {
    public interface Handler {
        void handle(ServerPlayer sender, String action, UUID target);
    }

    public static void register(PayloadRegistrar reg, Handler handler) {
        reg.playToServer(
                CreatePartyC2S.TYPE,
                CreatePartyC2S.CODEC,
                (v, c) ->
                        handler.handle((ServerPlayer) c.player(), "create", c.player().getUUID()));
        reg.playToServer(
                InvitePlayerC2S.TYPE,
                InvitePlayerC2S.CODEC,
                (v, c) -> handler.handle((ServerPlayer) c.player(), "invite", v.targetId()));
        reg.playToServer(
                RespondInviteC2S.TYPE,
                RespondInviteC2S.CODEC,
                (v, c) ->
                        handler.handle(
                                (ServerPlayer) c.player(),
                                v.accept() ? "accept" : "decline",
                                v.partyId()));
        reg.playToServer(
                LeavePartyC2S.TYPE,
                LeavePartyC2S.CODEC,
                (v, c) -> handler.handle((ServerPlayer) c.player(), "leave", c.player().getUUID()));
        reg.playToServer(
                KickMemberC2S.TYPE,
                KickMemberC2S.CODEC,
                (v, c) -> handler.handle((ServerPlayer) c.player(), "kick", v.targetId()));
        reg.playToServer(
                TransferLeaderC2S.TYPE,
                TransferLeaderC2S.CODEC,
                (v, c) -> handler.handle((ServerPlayer) c.player(), "promote", v.targetId()));
        reg.playToServer(
                DisbandPartyC2S.TYPE,
                DisbandPartyC2S.CODEC,
                (v, c) ->
                        handler.handle((ServerPlayer) c.player(), "disband", c.player().getUUID()));
        reg.playToClient(SyncPartyStateS2C.TYPE, SyncPartyStateS2C.CODEC);
        reg.playToClient(SyncTelemetryDeltaS2C.TYPE, SyncTelemetryDeltaS2C.CODEC);
        reg.playToClient(SyncPendingInvitesS2C.TYPE, SyncPendingInvitesS2C.CODEC);
        reg.playToClient(PartyFeedbackS2C.TYPE, PartyFeedbackS2C.CODEC);
    }
}
