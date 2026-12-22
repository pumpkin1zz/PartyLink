package com.pumpkin1zz.partylink.client.hud;

/**
 * 危急态的头像、名字和心槽共享客户端节拍，复活提示独立慢呼吸。
 */
public final class VitalAlert {
    public static boolean isCritical(boolean alive, float hp, float max) {
        return alive && max > 0f && hp <= max * .25f;
    }

    private static float pulse(long millis, long period) {
        return (float) (.5 - .5 * Math.cos(Math.TAU * Math.floorMod(millis, period) / period));
    }

    public static float criticalPulse(long millis) {
        return pulse(millis, 850);
    }

    public static int criticalNameColor(long millis) {
        int channel = 0x55 + Math.round(0x84 * criticalPulse(millis));
        return 0xffff0000 | channel << 8 | channel;
    }

    public static int criticalAvatarTint(long millis) {
        int alpha = 0x18 + Math.round(0x3c * criticalPulse(millis));
        return alpha << 24 | 0xff2a32;
    }

    public static boolean criticalContainerBlink(long millis) {
        return Math.floorMod(millis / 425L, 2L) == 0;
    }

    public static int deadStatusColor(long millis) {
        int alpha = 0x98 + Math.round(0x60 * pulse(millis, 2000));
        return alpha << 24 | 0xff7878;
    }
}
