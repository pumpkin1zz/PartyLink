package com.pumpkin1zz.partylink.client.screen;

import net.minecraft.network.chat.Component;

/**
 * 管理页只展示服务端确认的规则。点击仅发送意图，修订号变化后再刷新。
 */
public interface PartyRuleToggle {
    Component label();

    Component buttonText();

    int buttonColor();

    int revision();

    void toggle();
}
