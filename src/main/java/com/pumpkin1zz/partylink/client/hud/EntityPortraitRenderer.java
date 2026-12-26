package com.pumpkin1zz.partylink.client.hud;

import com.pumpkin1zz.partylink.client.state.ClientPartyCache;
import com.pumpkin1zz.partylink.network.dto.TelemetryDto.EntityAvatar;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.registries.BuiltInRegistries;

import org.joml.Quaternionf;
import org.joml.Vector2f;
import org.joml.Vector3f;

record EntityPortraitRenderer(ClientPartyCache cache) {
    void draw(GuiGraphicsExtractor g, EntityAvatar avatar, int x, int y, int size) {
        var mc = Minecraft.getInstance();
        var entity = mc.level.getEntity(avatar.entityId());
        if (entity == null || !BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).equals(avatar.entityType())) {
            entity = cache.preview(avatar.entityType());
        }
        if (entity == null) return;
        var min = g.pose().transformPosition(x, y, new Vector2f());
        var max = g.pose().transformPosition(x + size, y + size, new Vector2f());
        int left = Math.round(min.x), top = Math.round(min.y);
        int right = Math.round(max.x), bottom = Math.round(max.y);
        try {
            var renderer = mc.getEntityRenderDispatcher().getRenderer(entity);
            var state = renderer.createRenderState(entity, 1.0f);
            state.shadowPieces.clear();
            state.outlineColor = 0;
            state.nameTag = null;
            state.leashStates = null;
            if (state instanceof LivingEntityRenderState living) {
                living.bodyRot = 180;
                living.yRot = living.xRot = 0;
            }
            float scale = (right - left) / Math.max(state.boundingBoxWidth, state.boundingBoxHeight * .34f);
            var translation = new Vector3f(0, state.eyeHeight - (bottom - top) * .05f / scale, 0);
            g.entity(state, scale, translation, new Quaternionf().rotateZ((float) Math.PI), null,
                    left, top, right, bottom);
        } catch (RuntimeException failure) {
            g.text(mc.font, "?", x, y, 0xffffffff);
        }
    }
}
