package dev.ramiro.client.mixin;

import dev.ramiro.AbilityBooks;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LocalPlayer.class)
public class LocalPlayerMixin {
    @Inject(method = "drop", at = @At("HEAD"), cancellable = true, require = 0)
    private void ramiro$keepBook(CallbackInfoReturnable<Boolean> cir) {
        if (AbilityBooks.isBook(((LivingEntity) (Object) this).getMainHandItem())) cir.setReturnValue(false);
    }
}
