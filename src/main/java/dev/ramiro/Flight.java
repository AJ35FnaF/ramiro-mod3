package dev.ramiro;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** Creative-style flight; the client adds the missile boost, the server handles impacts. */
public final class Flight {
    private static final String TAG = "ramiro_flight";
    private static final Map<UUID, Double> SPEED = new HashMap<>();
    private static final Map<UUID, Vec3> LAST = new HashMap<>();
    private static final Map<UUID, Integer> HIT_AGAIN = new HashMap<>();
    private static final Map<UUID, Integer> GRACE = new HashMap<>();

    static void toggle(ServerPlayer p) {
        if (LAST.containsKey(p.getUUID())) {
            stop(p);
            return;
        }
        enable(p);
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        Abilities.push(p, 0, 0.6, 0);
    }

    static void enable(ServerPlayer p) {
        if (LAST.containsKey(p.getUUID())) return;
        p.addTag(TAG);
        p.getAbilities().mayfly = true;
        p.onUpdateAbilities();
        LAST.put(p.getUUID(), p.position());
        ServerPlayNetworking.send(p, new Payloads.Effect(Payloads.FLIGHT, 1));
        Fx.sound(p, Fx.vanilla("entity.firework_rocket.launch"), 2.0F, 0.6F);
    }

    /** Also used on join, to clear flight left over from a restart. */
    static void stop(ServerPlayer p) {
        boolean had = LAST.remove(p.getUUID()) != null;
        if (!p.removeTag(TAG) && !had) return;
        if (!p.isCreative() && !p.isSpectator()) {
            p.getAbilities().mayfly = false;
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
            GRACE.put(p.getUUID(), p.level().getServer().getTickCount() + 200); // soft landing
        }
        ServerPlayNetworking.send(p, new Payloads.Effect(Payloads.FLIGHT, 0));
    }

    static boolean safe(UUID id, int now) {
        return LAST.containsKey(id) || GRACE.getOrDefault(id, 0) > now;
    }

    static void tick(MinecraftServer server) {
        int now = server.getTickCount();
        for (var entry : LAST.entrySet()) {
            ServerPlayer p = server.getPlayerList().getPlayer(entry.getKey());
            if (p == null) continue;
            Vec3 previous = entry.getValue();
            entry.setValue(p.position());
            double speed = p.position().distanceTo(previous);
            double before = SPEED.getOrDefault(entry.getKey(), 0.0);
            SPEED.put(entry.getKey(), speed);
            if (before > 0.9 && p.onGround()) { // slammed into the ground
                ServerLevel ground = (ServerLevel) p.level();
                Seismic.crater(ground, p.blockPosition().below(), 5);
                blast(p, p.getBoundingBox().inflate(6), now);
                SPEED.put(entry.getKey(), 0.0);
                GRACE.put(entry.getKey(), now + 60);
                continue;
            }
            if (speed < 0.9 || speed > 10) continue;

            ServerLevel level = (ServerLevel) p.level();
            level.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.8, p.getZ(), 4, 0.15, 0.15, 0.15, 0.01);
            level.sendParticles(ParticleTypes.END_ROD, previous.x, previous.y + 0.8, previous.z, 2, 0.1, 0.1, 0.1, 0.02);
            Fx.ring(level, ParticleTypes.SNOWFLAKE, p.getX(), p.getY() + 0.8, p.getZ(), 1.0, 8);
            // damage radius along the whole path of this tick
            blast(p, p.getBoundingBox().expandTowards(previous.subtract(p.position())).inflate(3.5), now);
        }
    }

    private static void blast(ServerPlayer p, net.minecraft.world.phys.AABB area, int now) {
        ServerLevel level = (ServerLevel) p.level();
        for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, area, e -> Targeting.valid(p, e))) {
            if (HIT_AGAIN.getOrDefault(t.getUUID(), 0) > now) continue;
            HIT_AGAIN.put(t.getUUID(), now + 20);
            t.hurtServer(level, Abilities.source(level, Abilities.RAM, p), 12.0F);
            Vec3 away = t.position().subtract(p.position()).normalize();
            Abilities.push(t, away.x * 2.4, 0.9, away.z * 2.4);
            level.sendParticles(ParticleTypes.EXPLOSION, t.getX(), t.getY() + 1, t.getZ(), 3, 0.4, 0.4, 0.4, 0);
            Fx.sound(t, Fx.vanilla("entity.generic.explode"), 1.5F, 1.4F);
        }
    }

    static void forget(UUID id) {
        LAST.remove(id);
    }

    static void reset() {
        LAST.clear();
        HIT_AGAIN.clear();
        GRACE.clear();
    }
}
