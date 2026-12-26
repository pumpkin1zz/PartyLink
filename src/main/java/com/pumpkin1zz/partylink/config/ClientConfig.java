package com.pumpkin1zz.partylink.config;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

public final class ClientConfig {
    public enum EffectMode {
        // 显示所有生效中的状态。
        ALL,
        // 仅显示有害状态。
        HARMFUL_ONLY,
        // 不显示状态图标和计时。
        OFF
    }

    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();
    public static final ModConfigSpec.BooleanValue hudEnabled = B.define("hudEnabled", true);

    public static final ModConfigSpec.BooleanValue showSelf = B.define("showSelf", false);
    public static final ModConfigSpec.BooleanValue showOffline = B.define("showOffline", true);
    public static final ModConfigSpec.BooleanValue showAvatar = B.define("showAvatar", true);
    public static final ModConfigSpec.EnumValue<EffectMode> effectMode =
            B.defineEnum("effectMode", EffectMode.ALL);
    public static final ModConfigSpec.BooleanValue showArmor = B.define("showArmor", true);
    public static final ModConfigSpec.BooleanValue showHunger = B.define("showHunger", true);
    public static final ModConfigSpec.BooleanValue selfFirst = B.define("selfFirst", true);
    public static final ModConfigSpec.DoubleValue x = B.defineInRange("x", 0.025, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue y = B.defineInRange("y", 0.18, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue scale = B.defineInRange("scale", 1.0, 0.5, 1.5);
    public static final ModConfigSpec.ConfigValue<List<? extends String>> resourceBarOrder =
            B.defineListAllowEmpty("resourceBarOrder", List::of, () -> "",
                    v -> v instanceof String s && ResourceLocation.tryParse(s) != null);
    public static final ModConfigSpec SPEC = B.build();
}
