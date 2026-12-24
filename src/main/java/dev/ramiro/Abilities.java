package dev.ramiro;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.*;

public final class Abilities {
    static final int WHISTLE_RADIUS = 96;
    public static final ResourceKey<DamageType> ERASE = key("erase"), SONIC = key("sonic"), RAM = key("ram"), EXAM = key("exam");

    private static final Map<UUID, Launch> LAUNCHED = new HashMap<>();

    private static final class Launch {
        final LivingEntity entity;
        final Vec3 dir;
        double peak;
        int age;
        Launch(LivingEntity entity, Vec3 dir) { this.entity = entity; this.dir = dir; this.peak = entity.getY(); }
    }

    private static ResourceKey<DamageType> key(String name) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, RamiroMod.id(name));
    }

    static DamageSource source(ServerLevel level, ResourceKey<DamageType> key, Entity attacker) {
        return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(key), attacker);
    }

    static void push(LivingEntity t, double x, double y, double z) {
        t.setDeltaMovement(x, y, z);
        t.syncVelocity = true;
        if (t instanceof ServerPlayer sp) sp.connection.send(new ClientboundSetEntityMotionPacket(sp));
    }

    /** Books mode: the flag is the hand. Menu mode: false = right click, true = left click. */
    static void cast(ServerPlayer p, boolean second) {
        if (!Roles.isRamiro(p) || !p.isAlive() || p.isSpectator() || Sequences.isTarget(p.getUUID())
                || Possess.isController(p.getUUID())) return;
        Ability a;
        if (Loadout.menuMode(p.getUUID())) {
            a = Loadout.active(p.getUUID(), second);
        } else {
            var held = p.getItemInHand(second ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
            a = held.getItem() instanceof AbilityBook book ? book.ability : null;
        }
        if (a == null) return;
        if (a == Ability.TELEKINESIS && Powers.release(p)) return;

        LivingEntity target = a.reach > 0 ? Targeting.find(p, a.reach) : null;
        switch (a) {
            case DISINTEGRATION -> {
                if (target != null) Sequences.start(p, target, 1, 30);
                else Powers.disintegrateBlocks(p);
            }
            case SONIC_WHISTLE -> whistle(p);
            case SEISMIC_JUMP -> Seismic.leap(p);
            case FLIGHT -> Flight.toggle(p);
            case MORPH -> Morph.cast(p, target);
            case SIZE -> Powers.chooseSize(p, target == null ? p : target);
            default -> {
                if (target == null) return;
                switch (a) {
                    case MATH_ELIMINATION -> Sequences.start(p, target, 2, 80);
                    case SONIC_PUNCH -> punch(p, target);
                    case MATH_EXAM -> { if (target instanceof ServerPlayer victim) Exams.start(p, victim); }
                    case LIMB -> Powers.chooseLimb(p, target);
                    case TELEKINESIS -> Powers.grab(p, target);
                    case POSSESS -> Possess.start(p, target);
                    default -> { }
                }
            }
        }
    }

    private static void whistle(ServerPlayer p) {
        ServerLevel level = (ServerLevel) p.level();
        float pitch = 0.75F + level.getRandom().nextFloat() * 0.6F;
        Fx.sound(p, RamiroMod.WHISTLE, WHISTLE_RADIUS / 16.0F, pitch); // volume x 16 = audible blocks
        for (int i = 1; i <= 7; i++) {
            Fx.ring(level, RamiroMod.MATH.get(level.getRandom().nextInt(RamiroMod.MATH.size())),
                    p.getX(), p.getY() + 1, p.getZ(), i * 2.5, 16 + i * 8);
        }
        level.sendParticles(ParticleTypes.SONIC_BOOM, p.getX(), p.getY() + 1, p.getZ(), 1, 0, 0, 0, 0);

        for (ServerPlayer other : PlayerLookup.all(level.getServer())) {
            if (Roles.isRamiro(other)) continue;
            if (other.level() == level && other.distanceTo(p) <= WHISTLE_RADIUS) {
                ServerPlayNetworking.send(other, new Payloads.Effect(Payloads.FLASH, 40));
                ServerPlayNetworking.send(other, new Payloads.Effect(Payloads.HAZE, 140));
                other.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 140, 0, false, false));
            }
        }
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(32),
                e -> Targeting.valid(p, e) && !Roles.isRamiro(e))) {
            Vec3 away = e.position().subtract(p.position()).normalize();
            double force = 1.8 * Math.max(0, 1 - e.distanceTo(p) / 32.0);
            push(e, away.x * force, 0.25 + force * 0.3, away.z * force);
            e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 2));
        }
    }

    /** One heart on impact (lethal only at one heart left), then a fall that can never kill. */
    private static void punch(ServerPlayer p, LivingEntity t) {
        ServerLevel level = (ServerLevel) p.level();
        float health = t.getHealth();
        t.hurtServer(level, source(level, SONIC, p), health <= 2.0F ? Float.MAX_VALUE : Math.min(2.0F, health - 2.0F));
        Vec3 look = p.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z).normalize();
        LAUNCHED.put(t.getUUID(), new Launch(t, flat));
        push(t, flat.x * 3.8, 1.7, flat.z * 3.8);
        double y = t.getY() + t.getBbHeight() / 2;
        level.sendParticles(ParticleTypes.SONIC_BOOM, t.getX(), y, t.getZ(), 3, 0.4, 0.4, 0.4, 0);
        level.sendParticles(ParticleTypes.CRIT, t.getX(), y, t.getZ(), 40, 0.4, 0.5, 0.4, 0.8);
        for (int i = 1; i <= 3; i++) Fx.ring(level, ParticleTypes.END_ROD, t.getX(), y, t.getZ(), i * 0.6, 20 + i * 8);
        Fx.sound(t, Fx.vanilla("entity.warden.sonic_boom"), 2.0F, 1.4F);
        Fx.sound(t, Fx.vanilla("entity.generic.explode"), 1.0F, 1.6F);
    }

    static boolean isLaunched(UUID id) {
        return LAUNCHED.containsKey(id);
    }

    static void tickLaunched(MinecraftServer server) {
        LAUNCHED.values().removeIf(l -> {
            LivingEntity t = l.entity;
            if (t.isRemoved() || !t.isAlive()) return true;
            ServerLevel level = (ServerLevel) t.level();
            l.age++;
            l.peak = Math.max(l.peak, t.getY());
            if (l.age <= 8) push(t, l.dir.x * 3.4, Math.max(t.getDeltaMovement().y, 0.55 - l.age * 0.05), l.dir.z * 3.4);
            level.sendParticles(ParticleTypes.CLOUD, t.getX(), t.getY() + 0.8, t.getZ(), 3, 0.15, 0.15, 0.15, 0.01);
            if (l.age < 12 || !(t.onGround() || t.isInWater())) return l.age > 400;
            if (!t.isInWater()) {
                float damage = Math.min((float) ((l.peak - t.getY() - 3) * 1.5 + 2), t.getHealth() - 2.0F);
                if (damage > 0) t.hurtServer(level, source(level, SONIC, null), damage);
                level.sendParticles(ParticleTypes.EXPLOSION, t.getX(), t.getY(), t.getZ(), 4, 1, 0.2, 1, 0);
                Fx.sound(t, Fx.vanilla("entity.generic.explode"), 1.5F, 0.8F);
            }
            return true;
        });
    }

    static void forget(UUID id) { }

    static void reset() {
        LAUNCHED.clear();
    }
}
