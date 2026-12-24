package dev.ramiro;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;

public final class Fx {
    /** Vanilla sounds by id, so renamed SoundEvents constants cannot break the build. */
    static SoundEvent vanilla(String path) {
        return SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace(path));
    }

    static void sound(Entity at, SoundEvent sound, float volume, float pitch) {
        at.level().playSound(null, at.getX(), at.getY(), at.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
    }

    /** Custom snap layered with vanilla ice, so it is still audible if the .ogg is replaced or broken. */
    static void coldSnap(Entity at, float pitch) {
        sound(at, RamiroMod.COLD_SNAP, 2.0F, pitch);
        sound(at, vanilla("block.glass.break"), 0.7F, 1.8F);
        sound(at, vanilla("block.powder_snow.break"), 1.2F, 0.6F);
    }

    static void ring(ServerLevel level, ParticleOptions type, double x, double y, double z, double radius, int points) {
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2 * i / points;
            level.sendParticles(type, x + Math.cos(a) * radius, y, z + Math.sin(a) * radius, 0,
                    Math.cos(a), 0.05, Math.sin(a), 0.15);
        }
    }
}
