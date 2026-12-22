package com.pumpkin1zz.partylink.feature.marker;

public enum PingKind {
    // 固定位置
    LOCATION(0xff58d8ff),
    // 跟随生物
    TARGET(0xffff6642);
    public final int color;

    PingKind(int color) {
        this.color = color;
    }
}
