package dev.ramiro.client.mixin;

import dev.ramiro.client.SkinOverride;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayer.class)
public class AbstractClientPlayerMixin {
    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void ramiro$skin(CallbackInfoReturnable<PlayerSkin> cir) {
        cir.setReturnValue(SkinOverride.apply(((Entity) (Object) this).getUUID(), cir.getReturnValue()));
    }
}
