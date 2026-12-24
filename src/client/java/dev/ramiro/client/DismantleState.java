package dev.ramiro.client;

/** Added to LivingEntityRenderState by mixin. missing: bit per ripped part, -1 = hide everything. */
public interface DismantleState {
    void ramiro$set(int mode, float progress, int missing);
    int ramiro$mode();
    float ramiro$progress();
    int ramiro$missing();
}
