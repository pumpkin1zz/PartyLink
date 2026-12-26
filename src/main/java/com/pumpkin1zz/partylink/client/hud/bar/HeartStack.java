package com.pumpkin1zz.partylink.client.hud.bar;

import java.util.List;

record HeartStack(int layer, int points) {
    enum Palette {
        RED(0xffff9292),
        ORANGE(0xffffae65),
        BLUE(0xff82caff),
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
