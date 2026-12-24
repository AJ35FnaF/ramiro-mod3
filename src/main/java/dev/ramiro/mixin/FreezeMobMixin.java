package dev.ramiro.mixin;

import dev.ramiro.Sequences;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A targeted mob is not ticked: no AI, movement, attacks or creeper fuse. */
@Mixin(ServerLevel.class)
public class FreezeMobMixin {
    @Inject(method = "tickNonPassenger", at = @At("HEAD"), cancellable = true)
    private void ramiro$freeze(Entity entity, CallbackInfo ci) {
        if (!(entity instanceof ServerPlayer) && Sequences.isTarget(entity.getUUID())) ci.cancel();
    }
}
