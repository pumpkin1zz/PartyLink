package com.pumpkin1zz.partylink.feature.marker;

import org.joml.Matrix4f;
import org.joml.Vector4f;

/**
 * 仅前方目标可做透视除法。背向时保留相机空间左右关系，以射线与安全框的首个交点定位箭头。
 */
public record ScreenProjection(boolean onScreen, float x, float y, double angle) {
    public static ScreenProjection project(
            double dx,
            double dy,
            double dz,
            Matrix4f view,
            Matrix4f projection,
            int width,
            int height,
            int margin) {
        var v = new Vector4f((float) dx, (float) dy, (float) dz, 1).mul(view);
        var c = new Vector4f(v).mul(projection);
        float cx = width * .5f, cy = height * .5f;
        if (v.z < 0 && c.w > 0 && Math.abs(c.x) <= c.w && Math.abs(c.y) <= c.w)
            return new ScreenProjection(true, cx * (1 + c.x / c.w), cy * (1 - c.y / c.w), 0);
        float x = v.x, y = -v.y;
        if (Math.hypot(x, y) < 1e-5 * Math.max(1, Math.abs(v.z))) {
            x = 0;
            y = 1;
        }
        float t = Math.min((cx - margin) / Math.abs(x), (cy - margin) / Math.abs(y));
        return new ScreenProjection(false, cx + x * t, cy + y * t, Math.atan2(y, x));
    }
}
