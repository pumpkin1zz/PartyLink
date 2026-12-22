package com.pumpkin1zz.partylink.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class ServerConfig {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();
    public static final ModConfigSpec.IntValue maxMembers = B.defineInRange("maxMembers", 8, 2, 16);
    public static final ModConfigSpec.IntValue inviteSeconds =
            B.defineInRange("inviteSeconds", 60, 1, 3600);
    public static final ModConfigSpec.BooleanValue memberInvites = B.define("memberInvites", false);
    public static final ModConfigSpec.IntValue sampleTicks =
            B.defineInRange("sampleTicks", 4, 1, 100);
    public static final ModConfigSpec.BooleanValue defaultFriendlyFire =
            B.define("defaultFriendlyFire", false);
    public static final ModConfigSpec SPEC = B.build();
}
