package com.pumpkin1zz.partylink.client.key;

import net.minecraft.resources.Identifier;
import com.pumpkin1zz.partylink.client.screen.PartyManageScreen;
import com.pumpkin1zz.partylink.client.screen.PartyRuleToggle;
import com.pumpkin1zz.partylink.client.state.ClientPartyCache;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * 在原版处理社交快捷键之前消费按键，只在玩家已进世界且没有打开其他界面时生效。
 */
public record PartyKeyMappings(ClientPartyCache cache, List<PartyRuleToggle> rules, KeyMapping open) {
    public static final KeyMapping.Category CATEGORY = new KeyMapping.Category(Identifier.parse("rps:party"));
    public PartyKeyMappings(ClientPartyCache cache, List<PartyRuleToggle> rules) {
        this(cache, rules, new KeyMapping("key.rps.manage", GLFW.GLFW_KEY_P, CATEGORY));
    }

    public void tick(ClientTickEvent.Pre event) {
        var mc = Minecraft.getInstance();
        while (open.consumeClick()) {
            if (mc.player == null || mc.screen != null) {
                continue;
            }
            // 原版社交界面也默认绑定 P，同键时只消费这一次快捷键。
            if (open.same(mc.options.keySocialInteractions)) {
                mc.options.keySocialInteractions.consumeClick();
            }
            mc.setScreen(new PartyManageScreen(cache, rules));
        }
    }
}
