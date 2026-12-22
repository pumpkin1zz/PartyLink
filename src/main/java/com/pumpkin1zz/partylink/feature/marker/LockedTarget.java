package com.pumpkin1zz.partylink.feature.marker;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.*;

import java.util.Optional;

/**
 * 按下时锁定命中点。命令与按键共用射线，方块截断射程，避免选中墙后生物。
 */
public record LockedTarget(int entityId, Vec3 point, BlockPos block, Component title) {
    static final double RANGE = 96;

    public static LockedTarget pick(Player player, float partial) {
        var start = player.getEyePosition(partial);
        var block = player.pick(RANGE, partial, false);
        var end = block.getLocation();
        var hit =
                ProjectileUtil.getEntityHitResult(
                        player.level(),
                        player,
                        start,
                        end,
                        new AABB(start, end).inflate(1),
                        e ->
                                e instanceof LivingEntity
                                        && e.isAlive()
                                        && e.isPickable()
                                        && !e.isSpectator(),
                        .35f);
        if (hit != null) {
            var e = hit.getEntity();
            return new LockedTarget(e.getId(), e.position(), null, e.getDisplayName());
        }
        if (block instanceof BlockHitResult b && b.getType() == HitResult.Type.BLOCK) {
            return new LockedTarget(
                    -1,
                    end.add(Vec3.atLowerCornerOf(b.getDirection().getNormal()).scale(.15)),
                    b.getBlockPos(),
                    Component.literal(b.getBlockPos().toShortString()));
        }
        return new LockedTarget(-1, null, null, Component.translatable("rps.marker.none"));
    }

    boolean empty() {
        return point == null;
    }

    SendPingC2S ping(Optional<TargetMark> symbol) {
        return new SendPingC2S(
                entityId < 0 ? PingKind.LOCATION : PingKind.TARGET,
                symbol,
                entityId,
                point.x,
                point.y,
                point.z,
                block);
    }
}
