package dev.ramiro.client.mixin;

import dev.ramiro.client.DismantleState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(LivingEntityRenderState.class)
public class LivingEntityRenderStateMixin implements DismantleState {
    @Unique private int ramiro$mode;
    @Unique private float ramiro$progress;
    @Unique private int ramiro$missing;

    @Override public void ramiro$set(int mode, float progress, int missing) {
        ramiro$mode = mode;
        ramiro$progress = progress;
        ramiro$missing = missing;
    }
    @Override public int ramiro$missing() { return ramiro$missing; }
    @Override public int ramiro$mode() { return ramiro$mode; }
    @Override public float ramiro$progress() { return ramiro$progress; }
}
