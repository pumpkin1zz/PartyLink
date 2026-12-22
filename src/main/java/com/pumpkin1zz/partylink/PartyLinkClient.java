package com.pumpkin1zz.partylink;

import com.pumpkin1zz.partylink.client.hud.PartyListHudLayer;
import com.pumpkin1zz.partylink.client.key.PartyKeyMappings;
import com.pumpkin1zz.partylink.client.screen.PartyConfigScreen;
import com.pumpkin1zz.partylink.client.state.ClientPartyCache;
import com.pumpkin1zz.partylink.config.ClientConfig;
import com.pumpkin1zz.partylink.feature.friendlyfire.FriendlyFireClient;
import com.pumpkin1zz.partylink.feature.friendlyfire.FriendlyFireModule;
import com.pumpkin1zz.partylink.feature.marker.MarkerClient;
import com.pumpkin1zz.partylink.network.PartyNetwork;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;

import java.util.List;

/**
 * 仅物理客户端加载。网络接收、按键和 HUD 共享同一投影，断线时立即清空。
 */
@Mod(value = PartyLink.MODID, dist = Dist.CLIENT)
public class PartyLinkClient {
    public PartyLinkClient(ModContainer container, IEventBus bus) {
        var cache = new ClientPartyCache();
        PartyNetwork.receiveWith(cache::receive);
        bus.addListener(
                (RegisterGuiLayersEvent e) ->
                        e.registerBelow(
                                VanillaGuiLayers.CHAT,
                                ResourceLocation.fromNamespaceAndPath("rps", "party_list"),
                                new PartyListHudLayer(cache)));
        bus.addListener((RegisterKeyMappingsEvent e) -> e.register(PartyKeyMappings.OPEN));
        var game = NeoForge.EVENT_BUS;
        var marker = new MarkerClient(() -> cache.party().isPresent());
        game.register(marker);
        bus.addListener((RegisterKeyMappingsEvent e) -> e.register(marker.key));
        bus.addListener(
                (RegisterGuiLayersEvent e) ->
                        e.registerBelow(
                                VanillaGuiLayers.CHAT,
                                ResourceLocation.fromNamespaceAndPath("rps", "party_markers"),
                                marker.overlay));
        var fire = new FriendlyFireClient();
        game.addListener((FriendlyFireModule.Received e) -> fire.receive(e.allowed));
        game.addListener(new PartyKeyMappings(cache, List.of(fire))::tick);
        game.addListener(
                (ClientPlayerNetworkEvent.LoggingOut e) -> {
                    cache.clear();
                    fire.receive(false);
                });
        container.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
        container.registerExtensionPoint(
                IConfigScreenFactory.class, (mod, parent) -> new PartyConfigScreen(parent, cache));
    }
}
