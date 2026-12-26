package com.pumpkin1zz.partylink;

import com.pumpkin1zz.partylink.api.PartyApi;
import com.pumpkin1zz.partylink.config.ServerConfig;
import com.pumpkin1zz.partylink.feature.friendlyfire.FriendlyFireModule;
import com.pumpkin1zz.partylink.feature.marker.MarkerModule;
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
        bus.addListener(PartyApi::registerSession);
        var bridge = new ServerPartyEventBridge();
        NeoForge.EVENT_BUS.register(bridge);
        var marker = new MarkerModule();
        NeoForge.EVENT_BUS.register(marker);
        var fire = new FriendlyFireModule();
        NeoForge.EVENT_BUS.register(fire);
        bus.addListener(
                (RegisterPayloadHandlersEvent e) -> {
                    var registrar = e.registrar("5");
                    PartyNetwork.register(registrar, bridge::handleIntent);
                    fire.register(registrar);
                    marker.register(registrar);
                });
        container.registerConfig(ModConfig.Type.SERVER, ServerConfig.SPEC);
    }
}
