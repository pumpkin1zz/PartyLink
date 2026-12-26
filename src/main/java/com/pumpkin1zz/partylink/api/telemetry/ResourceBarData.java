package com.pumpkin1zz.partylink.api.telemetry;

import net.minecraft.resources.ResourceLocation;

public record ResourceBarData(
        ResourceLocation id, float current, float max, int colorRgb, int displayOrder) {
    public static ResourceBarData health(float hp, float max) {
        return new ResourceBarData(PartyBarIds.HEALTH, hp, max, 0xff3030, 0);
    }

    public static ResourceBarData shield(float amount) {
        return new ResourceBarData(PartyBarIds.SHIELD, amount, Math.max(20, amount), 0xffd674, 1);
    }

    public static ResourceBarData hunger(float food) {
        return new ResourceBarData(PartyBarIds.HUNGER, food, 20, 0xc77a48, 2);
    }

    public static ResourceBarData armor(float armor) {
        return new ResourceBarData(PartyBarIds.ARMOR, armor, 20, 0xdddddd, 3);
    }
}
