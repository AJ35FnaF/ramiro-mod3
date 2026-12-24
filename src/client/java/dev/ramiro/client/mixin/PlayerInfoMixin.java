package dev.ramiro.client.mixin;

import com.mojang.authlib.GameProfile;
import dev.ramiro.client.SkinOverride;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Tab list heads. */
@Mixin(PlayerInfo.class)
public class PlayerInfoMixin {
    @Shadow @Final private GameProfile profile;

    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void ramiro$skin(CallbackInfoReturnable<PlayerSkin> cir) {
        cir.setReturnValue(SkinOverride.apply(profile.id(), cir.getReturnValue()));
    }
}
