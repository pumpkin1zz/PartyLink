package com.pumpkin1zz.partylink.feature.marker;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.Util;
import net.minecraft.client.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.network.PacketDistributor;

import org.lwjgl.glfw.GLFW;

import java.util.*;
import java.util.function.BooleanSupplier;

/**
 * 一次按压只拾取一次目标。打开轮盘后原版会释放按键映射，故改由轮盘监听物理松键。
 */
public final class MarkerClient {
    public final KeyMapping key =
            new KeyMapping("key.rps.marker", GLFW.GLFW_KEY_V, "key.categories.multiplayer");
    public final MarkerOverlayLayer overlay = new MarkerOverlayLayer();
    private final BooleanSupplier inParty;
    private LockedTarget locked;
    private long pressed;

    public MarkerClient(BooleanSupplier inParty) {
        this.inParty = inParty;
    }

    @SubscribeEvent
    public void receive(MarkerModule.Received e) {
        overlay.receive(e.snapshot);
    }

    @SubscribeEvent
    public void logout(ClientPlayerNetworkEvent.LoggingOut e) {
        locked = null;
        overlay.reset();
    }

    @SubscribeEvent
    public void capture(RenderLevelStageEvent e) {
        overlay.capture(e);
    }

    private boolean held() {
        long window = Minecraft.getInstance().getWindow().getWindow();
        var k = key.getKey();
        return k.getType() == InputConstants.Type.MOUSE
                ? GLFW.glfwGetMouseButton(window, k.getValue()) == GLFW.GLFW_PRESS
                : InputConstants.isKeyDown(window, k.getValue());
    }

    @SubscribeEvent
    public void tick(ClientTickEvent.Pre event) {
        var mc = Minecraft.getInstance();
        boolean ready =
                mc.player != null
                        && mc.level != null
                        && mc.screen == null
                        && inParty.getAsBoolean();
        long now = Util.getMillis();
        if (!ready) locked = null;
        while (key.consumeClick()) {
            if (ready && locked == null) {
                locked =
                        LockedTarget.pick(
                                mc.player, mc.getTimer().getGameTimeDeltaPartialTick(false));
                pressed = now;
            }
        }
        if (locked == null) return;
        if (now - pressed >= 200) {
            if (!locked.empty() || overlay.hasMarks())
                mc.setScreen(
                        new MarkerWheelScreen(
                                locked, key, this::held, inParty, overlay::hasEntries));
            locked = null;
        } else if (!key.isDown()) {
            if (!locked.empty()) PacketDistributor.sendToServer(locked.ping(Optional.empty()));
            locked = null;
        }
    }
}
