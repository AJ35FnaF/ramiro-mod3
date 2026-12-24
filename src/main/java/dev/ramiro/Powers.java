package dev.ramiro;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** Telekinesis, limb ripping, size control and block disintegration. */
public final class Powers {
    private static final class Grab {
        final LivingEntity target;
        final double distance;
        double speed;
        Grab(LivingEntity target, double distance) { this.target = target; this.distance = distance; }
    }

    private static final Map<UUID, Grab> GRABS = new HashMap<>();
    private static final Map<UUID, LivingEntity> CHOSEN = new HashMap<>();
    private static final Map<UUID, Integer> MASKS = new HashMap<>();   // victim -> missing parts
    private static final Map<UUID, Integer> IDS = new HashMap<>();     // victim -> entity id
    private static final float[] SIZES = {0.25F, 0.5F, 1.0F, 2.0F, 4.0F};

    // ---- blocks ----
    static void disintegrateBlocks(ServerPlayer p) {
        ServerLevel level = (ServerLevel) p.level();
        Vec3 start = p.getEyePosition();
        BlockHitResult hit = level.clip(new ClipContext(start, start.add(p.getViewVector(1.0F).scale(32)),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        if (hit.getType() != HitResult.Type.BLOCK) return;
        BlockPos center = hit.getBlockPos();
        int r = p.isShiftKeyDown() ? 3 : 1;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-r, -r, -r), center.offset(r, r, r))) {
            if (pos.distSqr(center) > r * r + 0.5 || level.getBlockState(pos).isAir()) continue;
            level.sendParticles(ParticleTypes.SQUID_INK, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0.02);
            level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 8, 0.35, 0.35, 0.35, 0.04);
            Seismic.crack(level, pos, true);
        }
        level.playSound(null, center.getX(), center.getY(), center.getZ(), RamiroMod.COLD_SNAP,
                net.minecraft.sounds.SoundSource.PLAYERS, 2.0F, 0.9F);
    }

    // ---- telekinesis ----
    static void grab(ServerPlayer p, LivingEntity target) {
        GRABS.put(p.getUUID(), new Grab(target, Math.max(3.0, p.distanceTo(target))));
        Fx.sound(target, Fx.vanilla("block.beacon.activate"), 1.5F, 1.6F);
    }

    /** True when something was being held. Sneaking throws it. */
    static boolean release(ServerPlayer p) {
        Grab g = GRABS.remove(p.getUUID());
        if (g == null) return false;
        if (p.isShiftKeyDown() && g.target.isAlive()) {
            Vec3 v = p.getLookAngle().scale(3.6);
            Abilities.push(g.target, v.x, v.y + 0.3, v.z);
            Fx.sound(g.target, Fx.vanilla("entity.warden.sonic_boom"), 1.0F, 1.8F);
        }
        Fx.sound(p, Fx.vanilla("block.beacon.deactivate"), 1.0F, 1.6F);
        return true;
    }

    static boolean isHeld(UUID id) {
        return GRABS.values().stream().anyMatch(g -> g.target.getUUID().equals(id));
    }

    static void tick(MinecraftServer server) {
        GRABS.entrySet().removeIf(entry -> {
            ServerPlayer p = server.getPlayerList().getPlayer(entry.getKey());
            Grab g = entry.getValue();
            LivingEntity t = g.target;
            if (p == null || !p.isAlive() || !t.isAlive() || t.isRemoved() || t.level() != p.level()) return true;
            ServerLevel level = (ServerLevel) p.level();
            if (g.speed > 0.9 && t.onGround()) { // slammed against the ground
                t.hurtServer(level, Abilities.source(level, Abilities.RAM, p), (float) g.speed * 5.0F);
                level.sendParticles(ParticleTypes.EXPLOSION, t.getX(), t.getY(), t.getZ(), 6, 1, 0.2, 1, 0);
                Fx.sound(t, Fx.vanilla("entity.generic.explode"), 2.0F, 0.9F);
            }
            Vec3 goal = p.getEyePosition().add(p.getViewVector(1.0F).scale(g.distance)).subtract(0, t.getBbHeight() / 2, 0);
            Vec3 v = goal.subtract(t.position()).scale(0.45);
            if (v.length() > 2.5) v = v.normalize().scale(2.5);
            g.speed = v.length();
            Abilities.push(t, v.x, v.y + 0.04, v.z);
            Vec3 from = p.getEyePosition().subtract(0, 0.35, 0), ray = t.position().add(0, t.getBbHeight() / 2, 0).subtract(from);
            for (double i = 0.06; i < 1; i += 0.06) {
                Vec3 at = from.add(ray.scale(i));
                level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 1, 0.02, 0.02, 0.02, 0);
            }
            double a = server.getTickCount() * 0.45;
            level.sendParticles(ParticleTypes.PORTAL, t.getX() + Math.cos(a) * t.getBbWidth(), t.getY() + t.getBbHeight() / 2,
                    t.getZ() + Math.sin(a) * t.getBbWidth(), 4, 0.1, 0.3, 0.1, 0.1);
            return false;
        });
        // missing limbs keep bleeding sparks; legs keep the victim slow
        if (server.getTickCount() % 20 != 0) return;
        for (var e : MASKS.entrySet()) {
            ServerPlayer victim = server.getPlayerList().getPlayer(e.getKey());
            int legs = (e.getValue() >> 3 & 1) + (e.getValue() >> 4 & 1);
            if (victim != null && legs > 0)
                victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, legs * 3 - 1, false, false));
        }
    }

    // ---- limbs: 0 head, 1 right arm, 2 left arm, 3 right leg, 4 left leg ----
    static void chooseLimb(ServerPlayer p, LivingEntity target) {
        CHOSEN.put(p.getUUID(), target);
        ServerPlayNetworking.send(p, new Payloads.Msg(Payloads.PART, 0, 0));
    }

    static void rip(ServerPlayer p, int part) {
        LivingEntity t = CHOSEN.remove(p.getUUID());
        if (t == null || part < 0 || part > 4 || !t.isAlive() || p.distanceTo(t) > 14) return;
        ServerLevel level = (ServerLevel) p.level();
        int mask = MASKS.getOrDefault(t.getUUID(), 0) | 1 << part;
        MASKS.put(t.getUUID(), mask);
        IDS.put(t.getUUID(), t.getId());
        broadcast(level.getServer(), t.getId(), mask);
        double y = t.getY() + t.getBbHeight() * (part == 0 ? 0.9 : part < 3 ? 0.65 : 0.3);
        level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, t.getX(), y, t.getZ(), 30, 0.25, 0.2, 0.25, 0.3);
        level.sendParticles(ParticleTypes.CRIMSON_SPORE, t.getX(), y, t.getZ(), 40, 0.3, 0.2, 0.3, 0.1);
        Fx.sound(t, Fx.vanilla("entity.zombie.break_wooden_door"), 1.0F, 1.5F);
        Fx.coldSnap(t, 0.7F);
        if (part == 1) drop(t, net.minecraft.world.InteractionHand.MAIN_HAND);
        if (part == 2) drop(t, net.minecraft.world.InteractionHand.OFF_HAND);
        if (part == 3 || part == 4) t.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20 * 600, 3, false, false));
        t.hurtServer(level, Abilities.source(level, Abilities.ERASE, p), part == 0 ? Float.MAX_VALUE : 3.0F);
    }

    private static void drop(LivingEntity t, net.minecraft.world.InteractionHand hand) {
        var stack = t.getItemInHand(hand);
        if (stack.isEmpty() || AbilityBooks.isBook(stack)) return;
        t.level().addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(t.level(), t.getX(), t.getY() + 1, t.getZ(), stack.copy()));
        t.setItemInHand(hand, net.minecraft.world.item.ItemStack.EMPTY);
    }

    static boolean noRightArm(Entity e) {
        return (MASKS.getOrDefault(e.getUUID(), 0) & 2) != 0;
    }

    static void died(LivingEntity e) {
        // mobs keep the missing part on the corpse; players respawn whole
        if (e instanceof ServerPlayer && MASKS.remove(e.getUUID()) != null) {
            IDS.remove(e.getUUID());
            broadcast(((ServerLevel) e.level()).getServer(), e.getId(), 0);
        }
    }

    private static void broadcast(MinecraftServer server, int id, int mask) {
        PlayerLookup.all(server).forEach(o -> ServerPlayNetworking.send(o, new Payloads.Msg(Payloads.LIMBS, id, mask)));
    }

    static void sync(ServerPlayer p) {
        MASKS.forEach((uuid, mask) -> ServerPlayNetworking.send(p, new Payloads.Msg(Payloads.LIMBS, IDS.get(uuid), mask)));
    }

    // ---- size ----
    static void chooseSize(ServerPlayer p, LivingEntity target) {
        CHOSEN.put(p.getUUID(), target);
        ServerPlayNetworking.send(p, new Payloads.Msg(Payloads.SIZE, 0, 0));
    }

    static void resize(ServerPlayer p, int index) {
        LivingEntity t = CHOSEN.remove(p.getUUID());
        if (t == null || index < 0 || index >= SIZES.length || !t.isAlive()) return;
        AttributeInstance scale = t.getAttribute(Attributes.SCALE);
        if (scale == null) return;
        var id = RamiroMod.id("size");
        if (scale.hasModifier(id)) scale.removeModifier(id);
        if (SIZES[index] != 1.0F)
            scale.addPermanentModifier(new AttributeModifier(id, SIZES[index] - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        ServerLevel level = (ServerLevel) p.level();
        for (int i = 0; i < 4; i++)
            Fx.ring(level, ParticleTypes.END_ROD, t.getX(), t.getY() + i * 0.4 * SIZES[index], t.getZ(), 0.4 * SIZES[index], 20);
        Fx.sound(t, Fx.vanilla("entity.illusioner.cast_spell"), 1.5F, SIZES[index] > 1 ? 0.6F : 1.6F);
    }

    static void reset() {
        GRABS.clear();
        CHOSEN.clear();
        MASKS.clear();
        IDS.clear();
    }
}
