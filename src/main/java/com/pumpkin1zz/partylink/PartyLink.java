package com.pumpkin1zz.partylink;

import com.pumpkin1zz.partylink.config.ServerConfig;
import com.pumpkin1zz.partylink.network.PartyNetwork;
import com.pumpkin1zz.partylink.server.bridge.ServerPartyEventBridge;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * 组装公共端事件与协议。意图包只提供操作目标，身份取自连接，权限由服务端统一裁决。
 */
@Mod(PartyLink.MODID)
public class PartyLink {
    public static final String MODID = "rps";

    public PartyLink(IEventBus bus, ModContainer container) {
        var bridge = new ServerPartyEventBridge();
        NeoForge.EVENT_BUS.register(bridge);
        bus.addListener(
                (RegisterPayloadHandlersEvent e) -> PartyNetwork.register(e, bridge::handleIntent));
        container.registerConfig(ModConfig.Type.SERVER, ServerConfig.SPEC);
    }
}
