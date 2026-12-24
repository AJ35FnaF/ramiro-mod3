package dev.ramiro.mixin;

import dev.ramiro.Roles;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** The food bar is fixed at 20, so double capacity = half the drain. */
@Mixin(Player.class)
public class ExhaustionMixin {
    @ModifyVariable(method = "causeFoodExhaustion", at = @At("HEAD"), argsOnly = true)
    private float ramiro$halve(float amount) {
        return Roles.isRamiro((Entity) (Object) this) ? amount * 0.5F : amount;
    }
}
