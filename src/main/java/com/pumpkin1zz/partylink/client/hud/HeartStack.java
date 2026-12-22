package com.pumpkin1zz.partylink.client.hud;

import java.util.List;

/**
 * 每层容纳十颗心，余量按半心向上取整。恰好整层时仍显示满排，只有颜色循环，层号持续递增。
 */
record HeartStack(int layer, int points) {
    enum Palette {
        // 材质包提供的原版红心
        RED(0xffff9292),
        // 第二层炽焰橙
        ORANGE(0xffffae65),
        // 第三层天穹蓝
        BLUE(0xff82caff),
        // 第四层星辉紫
        PURPLE(0xffdbaaff);

        final int label;

        Palette(int label) {
            this.label = label;
        }
    }

    private static final List<Palette> CYCLE = List.of(Palette.values());

    static HeartStack of(float hp) {
        int layer = (int) Math.ceil(hp / 20.0);
        return new HeartStack(layer, layer == 0 ? 0 : (int) Math.ceil(hp - (layer - 1) * 20.0));
    }

    Palette top() {
        return CYCLE.get((layer - 1) % CYCLE.size());
    }

    Palette below() {
        return CYCLE.get((layer - 2) % CYCLE.size());
    }

    String multiplier() {
        return layer > 1 ? "×" + layer : "";
    }
}
