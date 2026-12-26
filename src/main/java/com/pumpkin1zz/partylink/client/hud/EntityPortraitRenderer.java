package com.pumpkin1zz.partylink.client.hud;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pumpkin1zz.partylink.client.state.ClientPartyCache;
import com.pumpkin1zz.partylink.network.dto.TelemetryDto.EntityAvatar;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.*;

import org.joml.Vector3f;

record EntityPortraitRenderer(ClientPartyCache cache) {
    void draw(GuiGraphics g, EntityAvatar avatar, int x, int y, int size) {
        var mc = Minecraft.getInstance();
        var entity = mc.level.getEntity(avatar.entityId());
        if (entity == null || !BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).equals(avatar.entityType())) {
            entity = cache.preview(avatar.entityType());
        }
        if (entity == null) return;
        var matrix = g.pose().last().pose();
        var min = matrix.transformPosition(x, y, 0, new Vector3f());
        var max = matrix.transformPosition(x + size, y + size, 0, new Vector3f());
        g.enableScissor(Math.round(min.x), Math.round(min.y), Math.round(max.x), Math.round(max.y));
        try {
            render(g, entity, x, y, size);
        } finally {
            g.disableScissor();
        }
    }

    private void render(GuiGraphics g, Entity entity, int x, int y, int size) {
        var dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        var pose = new PoseStack();
        pose.mulPose(g.pose().last().pose());
        pose.pushPose();
        float yaw = entity.getYRot(), pitch = entity.getXRot(), oldYaw = entity.yRotO, oldPitch = entity.xRotO;
        var living = entity instanceof LivingEntity l ? l : null;
        float body = 0, oldBody = 0, head = 0, oldHead = 0;
        if (living != null) {
            body = living.yBodyRot;
            oldBody = living.yBodyRotO;
            head = living.yHeadRot;
            oldHead = living.yHeadRotO;
            living.yBodyRot = living.yBodyRotO = living.yHeadRot = living.yHeadRotO = 180;
        }
        try {
            entity.setYRot(180);
            entity.setXRot(0);
            entity.yRotO = 180;
            entity.xRotO = 0;
            float scale = size / Math.max(entity.getBbWidth(), entity.getBbHeight() * .34f);
            pose.translate(x + size * .5f, y + size * .45f + entity.getEyeHeight() * scale, 50);
            pose.scale(scale, scale, -scale);
            pose.mulPose(Axis.ZP.rotationDegrees(180));
            Lighting.setupForEntityInInventory();
            dispatcher.setRenderShadow(false);
            try {
                dispatcher.render(entity, 0, 0, 0, 0, 1, pose, g.bufferSource(), LightTexture.FULL_BRIGHT);
            } catch (RuntimeException failure) {
                g.drawString(Minecraft.getInstance().font, "?", x, y, 0xffffffff);
            }
            g.flush();
        } finally {
            dispatcher.setRenderShadow(true);
            Lighting.setupFor3DItems();
            pose.popPose();
            entity.setYRot(yaw);
            entity.setXRot(pitch);
            entity.yRotO = oldYaw;
            entity.xRotO = oldPitch;
            if (living != null) {
                living.yBodyRot = body;
                living.yBodyRotO = oldBody;
                living.yHeadRot = head;
                living.yHeadRotO = oldHead;
            }
        }
    }
}
