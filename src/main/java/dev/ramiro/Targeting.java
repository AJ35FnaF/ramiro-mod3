package dev.ramiro;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class Targeting {
    public static boolean valid(ServerPlayer caster, LivingEntity e) {
        return e != caster && e.isAlive() && !e.isSpectator()
                && !(e instanceof Player p && p.isCreative()) && !Sequences.isTarget(e.getUUID()) && !Morph.isPuppet(e.getUUID());
    }

    /** Nearest living entity on the line of sight; blocks stop the ray. */
    public static LivingEntity find(ServerPlayer caster, double reach) {
        Vec3 start = caster.getEyePosition();
        Vec3 end = start.add(caster.getViewVector(1.0F).scale(reach));
        HitResult block = caster.level().clip(new ClipContext(start, end,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
        if (block.getType() != HitResult.Type.MISS) end = block.getLocation();

        LivingEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (LivingEntity e : caster.level().getEntitiesOfClass(LivingEntity.class,
                new AABB(start, end).inflate(1.0), e -> valid(caster, e))) {
            var hit = e.getBoundingBox().inflate(0.3).clip(start, end);
            if (hit.isPresent() && start.distanceToSqr(hit.get()) < bestDistance) {
                bestDistance = start.distanceToSqr(hit.get());
                best = e;
            }
        }
        return best;
    }
}
