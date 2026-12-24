package dev.ramiro.mixin;

import dev.ramiro.Roles;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LivingEntity.class)
public class SprintMixin {
    @ModifyVariable(method = "setSprinting", at = @At("HEAD"), argsOnly = true)
    private boolean ramiro$walkOnly(boolean sprinting) {
        return sprinting && !Roles.isRamiro((Entity) (Object) this);
    }
}
