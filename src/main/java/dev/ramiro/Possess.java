package dev.ramiro;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** Ramiro stays still and drives the victim. Keys: 1 W, 2 S, 4 A, 8 D, 16 jump, 32 sneak(exit), 64 attack, 128 use. */
public final class Possess {
    private static final class Link {
        final LivingEntity victim;
        final Vec3 anchor;
        int keys, age;
        float yaw, pitch;
        boolean attacked;
        Link(LivingEntity victim, Vec3 anchor) { this.victim = victim; this.anchor = anchor; }
    }

    private static final Map<UUID, Link> LINKS = new HashMap<>();

    static boolean isController(UUID id) { return LINKS.containsKey(id); }

    static void start(ServerPlayer p, LivingEntity victim) {
        if (Roles.isRamiro(victim) || LINKS.values().stream().anyMatch(l -> l.victim == victim)) return;
        Link link = new Link(victim, p.position());
        link.yaw = victim.getYRot();
        LINKS.put(p.getUUID(), link);
        if (victim instanceof ServerPlayer v) {
            v.closeContainer();
            ServerPlayNetworking.send(v, new Payloads.Msg(Payloads.CAMERA, -1, 1));
        }
        ServerPlayNetworking.send(p, new Payloads.Msg(Payloads.CAMERA, victim.getId(), 1));
        Fx.sound(victim, Fx.vanilla("entity.evoker.cast_spell"), 1.5F, 0.6F);
    }

    static void input(ServerPlayer p, Payloads.Input in) {
        Link link = LINKS.get(p.getUUID());
        if (link == null) return;
        link.keys = in.keys();
        link.yaw = in.yaw();
        link.pitch = in.pitch();
        if (link.victim instanceof ServerPlayer v) ServerPlayNetworking.send(v, in);
    }

    static void stop(ServerPlayer p) {
        Link link = LINKS.remove(p.getUUID());
        if (link == null) return;
        ServerPlayNetworking.send(p, new Payloads.Msg(Payloads.CAMERA, p.getId(), 0));
        if (link.victim instanceof ServerPlayer v) ServerPlayNetworking.send(v, new Payloads.Msg(Payloads.CAMERA, -1, 0));
        Fx.sound(p, Fx.vanilla("block.beacon.deactivate"), 1.0F, 0.8F);
    }

    /** A player leaving ends every link they are part of. */
    static void drop(ServerPlayer gone) {
        for (UUID id : List.copyOf(LINKS.keySet())) {
            ServerPlayer controller = gone.level().getServer().getPlayerList().getPlayer(id);
            if (id.equals(gone.getUUID()) || LINKS.get(id).victim == gone) {
                if (controller != null) stop(controller); else LINKS.remove(id);
            }
        }
    }

    static void tick(MinecraftServer server) {
        for (UUID id : List.copyOf(LINKS.keySet())) {
            Link link = LINKS.get(id);
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            LivingEntity v = link.victim;
            if (p == null) { LINKS.remove(id); continue; }
            if (!p.isAlive() || !v.isAlive() || v.isRemoved() || v.level() != p.level() || p.distanceTo(v) > 64) {
                stop(p);
                continue;
            }
            ServerLevel level = (ServerLevel) p.level();
            if (p.position().distanceToSqr(link.anchor) > 0.04) p.teleportTo(link.anchor.x, link.anchor.y, link.anchor.z);
            if (++link.age % 4 == 0) {
                Fx.ring(level, ParticleTypes.ENCHANT, v.getX(), v.getY() + v.getBbHeight() + 0.4, v.getZ(), 0.4, 8);
                Fx.ring(level, ParticleTypes.PORTAL, p.getX(), p.getY() + 0.1, p.getZ(), 0.8, 12);
            }
            if (v instanceof Mob mob) {
                mob.getNavigation().stop();
                mob.setYRot(link.yaw);
                mob.setYHeadRot(link.yaw);
                double forward = (link.keys & 1) - (link.keys >> 1 & 1), side = (link.keys >> 2 & 1) - (link.keys >> 3 & 1);
                double rad = Math.toRadians(link.yaw);
                double jump = (link.keys & 16) != 0 && mob.onGround() ? 0.45 : mob.getDeltaMovement().y;
                Abilities.push(mob, (-Math.sin(rad) * forward + Math.cos(rad) * side) * 0.3, jump,
                        (Math.cos(rad) * forward + Math.sin(rad) * side) * 0.3);
            }
            boolean attack = (link.keys & 64) != 0;
            if (attack && !link.attacked) {
                Vec3 eye = v.getEyePosition(), end = eye.add(v.getViewVector(1.0F).scale(4));
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, v.getBoundingBox().inflate(4),
                        e -> e != v && e != p && e.isAlive())) {
                    if (e.getBoundingBox().inflate(0.3).clip(eye, end).isEmpty()) continue;
                    e.hurtServer(level, Abilities.source(level, Abilities.SONIC, v), 4.0F);
                    break;
                }
            }
            link.attacked = attack;
        }
    }

    static void reset() { LINKS.clear(); }
}
