package com.pumpkin1zz.partylink;

import com.pumpkin1zz.partylink.client.hud.PartyListHudLayer;
import com.pumpkin1zz.partylink.client.key.PartyKeyMappings;
import com.pumpkin1zz.partylink.client.screen.PartyConfigScreen;
import com.pumpkin1zz.partylink.client.state.ClientPartyCache;
import com.pumpkin1zz.partylink.config.ClientConfig;
import com.pumpkin1zz.partylink.feature.friendlyfire.FriendlyFireClient;
import com.pumpkin1zz.partylink.feature.friendlyfire.FriendlyFireModule;
import com.pumpkin1zz.partylink.feature.marker.MarkerClient;
import com.pumpkin1zz.partylink.network.s2c.*;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

import net.minecraft.resources.Identifier;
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
        bus.addListener((RegisterClientPayloadHandlersEvent event) -> {
            event.register(SyncPartyStateS2C.TYPE, (v, c) -> cache.receive(v));
            event.register(SyncTelemetryDeltaS2C.TYPE, (v, c) -> cache.receive(v));
            event.register(SyncPendingInvitesS2C.TYPE, (v, c) -> cache.receive(v));
            event.register(PartyFeedbackS2C.TYPE, (v, c) -> cache.receive(v));
        });
        bus.addListener(
                (RegisterGuiLayersEvent e) ->
                        e.registerBelow(
                                VanillaGuiLayers.CHAT,
                                Identifier.fromNamespaceAndPath("rps", "party_list"),
                                new PartyListHudLayer(cache)));
        var game = NeoForge.EVENT_BUS;
        var fire = new FriendlyFireClient();
        var keys = new PartyKeyMappings(cache, List.of(fire));
        var marker = new MarkerClient(() -> cache.party().isPresent());
        game.register(marker);
        bus.addListener((RegisterKeyMappingsEvent e) -> {
            e.registerCategory(PartyKeyMappings.CATEGORY);
            e.register(keys.open());
            e.register(marker.key);
        });
        bus.addListener(
                (RegisterGuiLayersEvent e) ->
                        e.registerBelow(
                                VanillaGuiLayers.CHAT,
                                Identifier.fromNamespaceAndPath("rps", "party_markers"),
                                marker.overlay));
        game.addListener((FriendlyFireModule.Received e) -> fire.receive(e.allowed));
        game.addListener(keys::tick);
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
