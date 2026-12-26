package com.pumpkin1zz.partylink.clienttest.mixin;

import com.mojang.blaze3d.platform.InputConstants;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(InputConstants.class)
abstract class InputMixin {
    @Inject(method = "isKeyDown", at = @At("HEAD"), cancellable = true)
    private static void blockPolling(CallbackInfoReturnable<Boolean> callback) {
        callback.setReturnValue(false);
    }

    @Inject(method = {"grabOrReleaseMouse", "updateRawMouseInput"}, at = @At("HEAD"), cancellable = true)
    private static void blockCursorChanges(CallbackInfo callback) {
        callback.cancel();
    }
}
