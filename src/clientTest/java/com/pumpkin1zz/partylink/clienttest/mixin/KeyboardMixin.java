package com.pumpkin1zz.partylink.clienttest.mixin;

import net.minecraft.client.KeyboardHandler;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(KeyboardHandler.class)
abstract class KeyboardMixin {
    @Inject(method = {"keyPress", "charTyped"}, at = @At("HEAD"), cancellable = true)
    private void blockPhysicalKeys(CallbackInfo callback) {
        callback.cancel();
    }
}
