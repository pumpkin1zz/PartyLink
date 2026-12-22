package com.pumpkin1zz.partylink.feature.marker;

public enum TargetMark {
    // 集火第一目标
    ONE("1"),
    // 集火第二目标
    TWO("2"),
    // 集火第三目标
    THREE("3"),
    // 停火，避免攻击
    STOP("stop"),
    // 特别关注
    STAR("star");
    public final String id;
    public final int color = 0xfff29325;

    TargetMark(String id) {
        this.id = id;
    }
}
