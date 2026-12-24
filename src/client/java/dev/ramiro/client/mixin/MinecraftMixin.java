package dev.ramiro.client.mixin;

import dev.ramiro.client.ClientState;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public class MinecraftMixin {
    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void ramiro$leftClick(CallbackInfoReturnable<Boolean> cir) {
        if (ClientState.tryCast((Minecraft) (Object) this, true)) cir.setReturnValue(false);
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void ramiro$noMiningWithBooks(CallbackInfo ci) {
        Minecraft mc = (Minecraft) (Object) this;
        if (ClientState.holdingBook(mc)) ci.cancel();
    }

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void ramiro$rightClick(CallbackInfo ci) {
        if (ClientState.tryCast((Minecraft) (Object) this, false)) ci.cancel();
    }

    /** Lockdown: no attack, use, drop, hotbar or inventory input. */
    @Inject(method = "handleKeybinds", at = @At("HEAD"), cancellable = true)
    private void ramiro$locked(CallbackInfo ci) {
        if (ClientState.inputBlocked()) ci.cancel();
    }
}
