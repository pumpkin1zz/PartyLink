package com.pumpkin1zz.partylink.server.bridge;

import com.pumpkin1zz.partylink.network.s2c.PartyFeedbackS2C;
import com.pumpkin1zz.partylink.server.PartyServerRuntime;
import com.pumpkin1zz.partylink.server.command.PartyCommands;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * 命令注册早于世界加载，执行时才取得本次会话。
 */
public final class ServerPartyEventBridge {
    private PartyServerRuntime runtime;

    private PartyServerRuntime runtime() {
        return runtime;
    }

    /**
     * 网络层提供已认证的连接玩家。命令和界面共用领域结果，反馈只发给操作者。
     */
    public void handleIntent(ServerPlayer player, String action, java.util.UUID target) {
        var result = runtime.execute(player, action, target);
        String key = result.success() ? "rps.done." + action : "rps." + result.failure();
        PacketDistributor.sendToPlayer(player, new PartyFeedbackS2C(key, !result.success()));
    }

    @SubscribeEvent
    public void start(ServerStartingEvent e) {
        runtime = new PartyServerRuntime(e.getServer());
    }

    @SubscribeEvent
    public void stop(ServerStoppedEvent e) {
        runtime.close();
        runtime = null;
    }

    @SubscribeEvent
    public void commands(RegisterCommandsEvent e) {
        new PartyCommands(this::runtime).register(e.getDispatcher());
    }

    @SubscribeEvent
    public void login(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            runtime.login(p);
        }
    }

    @SubscribeEvent
    public void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            runtime.logout(p.getUUID());
        }
    }

    @SubscribeEvent
    public void tick(ServerTickEvent.Post e) {
        runtime.tick();
    }
}
