package dev.ramiro;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.*;

/** While equipped, every jump is a super jump that leaves an irregular bowl on landing. */
public final class Seismic {
    private static final Map<UUID, Integer> AIRBORNE = new HashMap<>();
    private static final Map<UUID, Integer> SAFE_UNTIL = new HashMap<>();
    private static final Map<UUID, Double> GROUND_Y = new HashMap<>();
    private static final List<Quake> QUAKES = new ArrayList<>();

    private static final class Quake {
        final ServerLevel level;
        final BlockPos center;
        final int radius, seed;
        int ring;
        Quake(ServerLevel level, BlockPos center, int radius) {
            this.level = level;
            this.center = center;
            this.radius = radius;
            this.seed = level.getRandom().nextInt(1000);
        }
    }

    private static boolean equipped(ServerPlayer p) {
        if (Loadout.menuMode(p.getUUID())) return Loadout.picks(p.getUUID()).contains(Ability.SEISMIC_JUMP);
        return isBook(p.getMainHandItem().getItem()) || isBook(p.getOffhandItem().getItem());
    }

    private static boolean isBook(net.minecraft.world.item.Item item) {
        return item instanceof AbilityBook b && b.ability == Ability.SEISMIC_JUMP;
    }

    static void leap(ServerPlayer p) {
        if (!p.onGround()) return;
        takeoff(p);
    }

    private static void takeoff(ServerPlayer p) {
        AIRBORNE.put(p.getUUID(), 0);
        Abilities.push(p, p.getLookAngle().x * 0.7, 1.15, p.getLookAngle().z * 0.7);
        Fx.sound(p, Fx.vanilla("entity.breeze.jump"), 2.0F, 0.7F);
        Fx.ring((ServerLevel) p.level(), ParticleTypes.CLOUD, p.getX(), p.getY() + 0.1, p.getZ(), 0.5, 32);
    }

    static void crater(ServerLevel level, BlockPos center, int radius) {
        QUAKES.add(new Quake(level, center, radius));
        double x = center.getX() + 0.5, y = center.getY() + 1.2, z = center.getZ() + 0.5;
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, x, y, z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, x, y, z, 40, radius / 2.0, 0.3, radius / 2.0, 0.03);
        level.playSound(null, x, y, z, Fx.vanilla("entity.generic.explode"), net.minecraft.sounds.SoundSource.PLAYERS, 4.0F, 0.6F);
    }

    static boolean safe(UUID id, int now) {
        return AIRBORNE.containsKey(id) || SAFE_UNTIL.getOrDefault(id, 0) > now;
    }

    static void tick(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            UUID id = p.getUUID();
            if (!Roles.isRamiro(p)) continue;
            if (p.onGround()) {
                GROUND_Y.put(id, p.getY());
            } else if (GROUND_Y.containsKey(id)) {
                // left the ground going up: that is a jump
                if (p.getY() > GROUND_Y.remove(id) + 0.15 && !AIRBORNE.containsKey(id)
                        && !p.getAbilities().flying && !p.isInWater() && equipped(p)) takeoff(p);
            }
        }
        AIRBORNE.entrySet().removeIf(entry -> {
            ServerPlayer p = server.getPlayerList().getPlayer(entry.getKey());
            int age = entry.getValue() + 1;
            entry.setValue(age);
            if (p == null || !p.isAlive() || age > 200 || p.getAbilities().flying) return true;
            if (age < 6 || !p.onGround()) return false;
            crater((ServerLevel) p.level(), p.blockPosition().below(), 9);
            SAFE_UNTIL.put(p.getUUID(), server.getTickCount() + 80);
            GROUND_Y.remove(p.getUUID());
            return true;
        });
        // two rings per tick: a visible shockwave without a lag spike
        QUAKES.removeIf(q -> {
            for (int n = 0; n < 2 && q.ring <= q.radius; n++, q.ring++) {
                for (int dx = -q.ring; dx <= q.ring; dx++) {
                    for (int dz = -q.ring; dz <= q.ring; dz++) {
                        double d = Math.sqrt(dx * dx + dz * dz);
                        if ((int) Math.round(d) != q.ring) continue;
                        double angle = Math.atan2(dz, dx);
                        double edge = q.radius * (0.86 + 0.14 * Math.sin(angle * 3 + q.seed) * Math.cos(angle * 5 + q.seed));
                        if (d > edge) continue;
                        double bowl = 1 - (d / edge) * (d / edge);
                        int depth = (int) Math.round(bowl * q.radius * 0.5 + Math.sin(dx * 1.7 + dz * 2.3 + q.seed) * 0.6);
                        for (int y = 1; y >= -depth; y--) crack(q.level, q.center.offset(dx, y, dz), (dx * 3 + dz + y) % 11 == 0);
                    }
                }
            }
            return q.ring > q.radius;
        });
    }

    static void crack(ServerLevel level, BlockPos pos, boolean dust) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || state.hasBlockEntity() || state.getDestroySpeed(level, pos) < 0) return;
        if (dust) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 8, 0.3, 0.2, 0.3, 0.1);
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    static void reset() {
        AIRBORNE.clear();
        SAFE_UNTIL.clear();
        GROUND_Y.clear();
        QUAKES.clear();
    }
}
