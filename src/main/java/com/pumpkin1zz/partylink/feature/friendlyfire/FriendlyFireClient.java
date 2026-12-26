package com.pumpkin1zz.partylink.feature.friendlyfire;

import com.pumpkin1zz.partylink.client.screen.PartyRuleToggle;

import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * 只在物理客户端装配。切换请求不预写状态，避免权限变化后显示未生效的规则。
 */
public final class FriendlyFireClient implements PartyRuleToggle {
    private boolean allowed;
    private int revision;

    public void receive(boolean value) {
        allowed = value;
        revision++;
    }

    public Component label() {
        return Component.translatable("rps.friendlyfire");
    }

    public Component buttonText() {
        return Component.translatable(allowed ? "rps.friendlyfire.on" : "rps.friendlyfire.off");
    }

    public int buttonColor() {
        return allowed ? 0xffff9a76 : 0xff62e6ac;
    }

    public int revision() {
        return revision;
    }

    public void toggle() {
        ClientPacketDistributor.sendToServer(new SetFriendlyFireC2S(!allowed));
    }
}
