package com.pumpkin1zz.partylink.clienttest.mixin;

import com.pumpkin1zz.partylink.clienttest.FreeCursor;

import net.minecraft.client.MouseHandler;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 仅自动验收加载。在原版重定位光标、设置 GLFW 禁用光标模式之前取消捕获，
 * 避免进档、关闭界面和重生时影响其他程序的鼠标。
 */
@Mixin(MouseHandler.class)
abstract class FreeCursorMixin implements FreeCursor {
    @Inject(method = {"onButton", "onMove", "onScroll", "onDrop", "cursorEntered", "releaseMouse"}, at = @At("HEAD"), cancellable = true)
    private void blockPhysicalMouse(CallbackInfo callback) {
        callback.cancel();
    }

    @Inject(method = "grabMouse", at = @At("HEAD"), cancellable = true)
    private void keepCursorFree(CallbackInfo callback) {
        callback.cancel();
    }
}
