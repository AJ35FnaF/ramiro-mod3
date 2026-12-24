package dev.ramiro;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** Disintegration (mode 1) and Mathematical Elimination (mode 2), with a total lockdown of the target. */
public final class Sequences {
    private static final class Sequence {
        final UUID caster;
        final LivingEntity target;
        final ServerLevel level;
        final Vec3 anchor;
        final int mode, duration;
        int age;

        Sequence(UUID caster, LivingEntity target, int mode, int duration) {
            this.caster = caster;
            this.target = target;
            this.level = (ServerLevel) target.level();
            this.anchor = target.position();
            this.mode = mode;
            this.duration = duration;
        }
    }

    private static final Map<UUID, Sequence> ACTIVE = new HashMap<>();

    public static boolean isTarget(UUID id) {
        return ACTIVE.containsKey(id);
    }

    static void start(ServerPlayer caster, LivingEntity target, int mode, int duration) {
        target.stopRiding();
        target.stopUsingItem();
        ACTIVE.put(target.getUUID(), new Sequence(caster.getUUID(), target, mode, duration));
        if (target instanceof ServerPlayer p) {
            p.closeContainer();
            ServerPlayNetworking.send(p, new Payloads.Effect(Payloads.LOCK, duration));
        }
        Fx.coldSnap(target, mode == 1 ? 1.0F : 1.25F);
        broadcast(caster.level().getServer(), new Payloads.Dismantle(target.getId(), mode, duration));
    }

    static void tick(MinecraftServer server) {
        for (Iterator<Sequence> it = ACTIVE.values().iterator(); it.hasNext(); ) {
            Sequence s = it.next();
            LivingEntity t = s.target;
            if (t.isRemoved() || !t.isAlive() || t.level() != s.level) {
                broadcast(server, new Payloads.Dismantle(t.getId(), 0, 0));
                if (t instanceof ServerPlayer p) ServerPlayNetworking.send(p, new Payloads.Effect(Payloads.LOCK, 0));
                it.remove();
                continue;
            }
            // Mobs are not ticked at all (FreezeMobMixin); players are pinned in place
            t.setDeltaMovement(Vec3.ZERO);
            if (t instanceof ServerPlayer p) {
                p.stopUsingItem();
                if (p.position().distanceToSqr(s.anchor) > 0.04) p.teleportTo(s.anchor.x, s.anchor.y, s.anchor.z);
            }
            particles(s);
            if (++s.age < s.duration) continue;

            it.remove();
            if (s.mode == 1) Shadows.spawn(s.level, t);
            Fx.coldSnap(t, 1.6F);
            Fx.ring(s.level, s.mode == 1 ? ParticleTypes.SMOKE : ParticleTypes.END_ROD,
                    t.getX(), t.getY() + t.getBbHeight() / 2, t.getZ(), 0.3, 40);
            t.hurtServer(s.level, Abilities.source(s.level, Abilities.ERASE,
                    server.getPlayerList().getPlayer(s.caster)), Float.MAX_VALUE);
        }
    }

    private static void particles(Sequence s) {
        LivingEntity t = s.target;
        RandomSource r = s.level.getRandom();
        int count = s.mode == 1 ? 4 + s.age / 2 : (s.age % 2 == 0 ? 3 : 0);
        for (int i = 0; i < count; i++) {
            double x = t.getX() + (r.nextDouble() - 0.5) * t.getBbWidth();
            double y = t.getY() + r.nextDouble() * t.getBbHeight();
            double z = t.getZ() + (r.nextDouble() - 0.5) * t.getBbWidth();
            ParticleOptions type = s.mode == 1
                    ? (r.nextBoolean() ? ParticleTypes.SMOKE : ParticleTypes.SQUID_INK)
                    : RamiroMod.MATH.get(r.nextInt(RamiroMod.MATH.size()));
            s.level.sendParticles(type, x, y, z, 0,
                    (r.nextDouble() - 0.5) * 0.12, 0.03 + r.nextDouble() * 0.08, (r.nextDouble() - 0.5) * 0.12, 1.0);
        }
        // cold helix around the target
        double a = s.age * 0.5, radius = t.getBbWidth() * 0.9;
        s.level.sendParticles(ParticleTypes.SNOWFLAKE, t.getX() + Math.cos(a) * radius,
                t.getY() + t.getBbHeight() * s.age / s.duration, t.getZ() + Math.sin(a) * radius, 2, 0.02, 0.02, 0.02, 0);
    }

    private static void broadcast(MinecraftServer server, Payloads.Dismantle payload) {
        PlayerLookup.all(server).forEach(p -> ServerPlayNetworking.send(p, payload));
    }

    static void reset() {
        ACTIVE.clear();
    }
}
