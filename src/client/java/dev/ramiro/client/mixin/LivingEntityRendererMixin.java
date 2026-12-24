package dev.ramiro.client.mixin;

import dev.ramiro.client.ClientState;
import dev.ramiro.client.DismantleState;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntityRenderer.class)
public class LivingEntityRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
            at = @At("TAIL"))
    private void ramiro$extract(LivingEntity entity, LivingEntityRenderState state, float partialTick, CallbackInfo ci) {
        ClientState.Effect effect = ClientState.EFFECTS.get(entity.getId());
        float progress = effect == null ? 0 : Math.min(1.0F, (effect.age + partialTick) / effect.duration);
        ((DismantleState) state).ramiro$set(effect == null ? 0 : effect.mode, progress, ClientState.missing(entity.getId()));
    }

    /** Vanilla shadow sized to each creature; the soft texture comes from the mod assets. */
    @Inject(method = "getShadowRadius(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;)F",
            at = @At("RETURN"), cancellable = true, require = 0)
    private void ramiro$fitShadow(LivingEntityRenderState state, CallbackInfoReturnable<Float> cir) {
        float radius = state.boundingBoxWidth * 0.8F + state.boundingBoxHeight * 0.06F;
        cir.setReturnValue(Math.max(0.2F, Math.min(4.0F, radius)));
    }
}
