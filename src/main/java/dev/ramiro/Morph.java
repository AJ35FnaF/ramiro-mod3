package dev.ramiro;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * Mobs: Ramiro turns invisible inside a harmless puppet of that mob and gets its powers.
 * Players: skin and inventory are cloned; the real inventory is restored on revert.
 */
public final class Morph {
    private static final class Form {
        String type;
        LivingEntity puppet;
        UUID skin;
        List<ItemStack> backup;
    }

    private static final Map<UUID, Form> FORMS = new HashMap<>();
    private static final Set<String> FLYERS = Set.of("minecraft:bat", "minecraft:phantom", "minecraft:bee", "minecraft:parrot",
            "minecraft:allay", "minecraft:vex", "minecraft:ghast", "minecraft:blaze", "minecraft:wither", "minecraft:ender_dragon");

    static boolean isPuppet(UUID id) {
        return FORMS.values().stream().anyMatch(f -> f.puppet != null && f.puppet.getUUID().equals(id));
    }

    private static void run(ServerLevel level, String command) {
        var server = level.getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withLevel(level).withSuppressedOutput(), command);
    }

    /** Aim at something to become it; click at nothing to go back. Ender, blaze and creeper powers: sneak + click. */
    static void cast(ServerPlayer p, LivingEntity target) {
        Form form = FORMS.get(p.getUUID());
        if (form != null && p.isShiftKeyDown()) { power(p, form.type); return; }
        if (target == null) { if (form != null) { burst(p); revert(p); } return; }
        revert(p);
        ServerLevel level = (ServerLevel) p.level();
        Form next = new Form();
        next.type = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).toString();
        burst(p);
        if (target instanceof ServerPlayer other) {
            next.skin = other.getUUID();
            next.backup = new ArrayList<>();
            var mine = p.getInventory();
            var theirs = other.getInventory();
            for (int i = 0; i < mine.getContainerSize(); i++) {
                next.backup.add(mine.getItem(i).copy());
                if (!AbilityBooks.isBook(mine.getItem(i))) mine.setItem(i, theirs.getItem(i).copy());
            }
            broadcast(level.getServer(), p.getUUID(), next.skin);
        } else {
            run(level, String.format(Locale.ROOT, "summon %s %.2f %.2f %.2f {NoAI:1b,Silent:1b,Invulnerable:1b,"
                    + "PersistenceRequired:1b,Tags:[\"ramiro_puppet\"]}", next.type, p.getX(), p.getY(), p.getZ()));
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(1.5), e -> e.tickCount == 0
                    && e != p && BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString().equals(next.type))) next.puppet = e;
            if (next.puppet == null) return;
            run(level, "team add ramiro_morph");
            run(level, "team modify ramiro_morph collisionRule never");
            run(level, "team join ramiro_morph " + next.puppet.getStringUUID());
            run(level, "team join ramiro_morph " + p.getName().getString());
            ServerPlayNetworking.send(p, new Payloads.Msg(Payloads.PUPPET, next.puppet.getId(), 0));
        }
        FORMS.put(p.getUUID(), next);
        kit(p, next.type);
    }

    private static void kit(ServerPlayer p, String type) {
        ServerLevel level = (ServerLevel) p.level();
        String name = p.getName().getString(), mark = "custom_data={ramiro_morph:1b}";
        if (type.endsWith("skeleton") || type.equals("minecraft:stray") || type.equals("minecraft:bogged")) {
            run(level, "give " + name + " minecraft:bow[" + mark + ",enchantments={\"minecraft:infinity\":1}]");
            run(level, "give " + name + " minecraft:arrow[" + mark + "] 1");
        }
        if (type.contains("piglin")) run(level, "give " + name + " minecraft:golden_sword[" + mark + "]");
        if (FLYERS.contains(type)) Flight.enable(p);
    }

    private static void effect(ServerPlayer p, String effect, int amplifier) {
        run((ServerLevel) p.level(), "effect give " + p.getName().getString() + " minecraft:" + effect + " 3 " + amplifier + " true");
    }

    static void tick(MinecraftServer server) {
        for (var entry : FORMS.entrySet()) {
            ServerPlayer p = server.getPlayerList().getPlayer(entry.getKey());
            Form form = entry.getValue();
            if (p == null || form.puppet == null) continue;
            LivingEntity puppet = form.puppet;
            puppet.teleportTo(p.getX(), p.getY(), p.getZ());
            puppet.setYRot(p.getYRot());
            puppet.setXRot(p.getXRot());
            puppet.setYHeadRot(p.getYRot());
            puppet.setYBodyRot(p.getYRot());
            if (server.getTickCount() % 20 != 0) continue;
            effect(p, "invisibility", 0);
            switch (form.type.replace("minecraft:", "")) {
                case "pig", "horse", "wolf", "fox", "ocelot", "cat" -> effect(p, "speed", 1);
                case "rabbit", "frog", "goat", "slime", "magma_cube" -> effect(p, "jump_boost", 3);
                case "spider", "cave_spider" -> { effect(p, "jump_boost", 2); effect(p, "night_vision", 0); }
                case "zombie", "husk", "iron_golem", "warden", "ravager" -> { effect(p, "strength", 2); effect(p, "resistance", 1); }
                case "chicken" -> effect(p, "slow_falling", 0);
                case "cod", "salmon", "squid", "drowned", "dolphin", "guardian", "turtle", "axolotl" -> {
                    effect(p, "water_breathing", 0);
                    effect(p, "dolphins_grace", 0);
                }
                case "blaze", "strider", "ghast", "wither_skeleton" -> effect(p, "fire_resistance", 0);
                default -> { }
            }
        }
    }

    private static void power(ServerPlayer p, String type) {
        ServerLevel level = (ServerLevel) p.level();
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        if (type.equals("minecraft:enderman")) {
            var hit = level.clip(new net.minecraft.world.level.ClipContext(eye, eye.add(look.scale(48)),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
            Vec3 to = hit.getLocation().subtract(look.scale(1.0));
            level.sendParticles(ParticleTypes.PORTAL, p.getX(), p.getY() + 1, p.getZ(), 60, 0.3, 0.8, 0.3, 0.5);
            p.teleportTo(to.x, to.y, to.z);
            level.sendParticles(ParticleTypes.PORTAL, to.x, to.y + 1, to.z, 60, 0.3, 0.8, 0.3, 0.5);
            Fx.sound(p, Fx.vanilla("entity.enderman.teleport"), 1.0F, 1.0F);
        } else if (type.equals("minecraft:blaze") || type.equals("minecraft:ghast")) {
            Vec3 from = eye.add(look.scale(2));
            run(level, String.format(Locale.ROOT, "summon minecraft:%s %.2f %.2f %.2f {Motion:[%.3fd,%.3fd,%.3fd]}",
                    type.endsWith("ghast") ? "fireball" : "small_fireball", from.x, from.y, from.z, look.x, look.y, look.z));
            Fx.sound(p, Fx.vanilla("entity.blaze.shoot"), 1.0F, 1.0F);
        } else if (type.equals("minecraft:creeper")) {
            effect(p, "resistance", 4);
            run(level, String.format(Locale.ROOT, "summon minecraft:tnt %.2f %.2f %.2f {fuse:0}", p.getX(), p.getY(), p.getZ()));
        } else {
            Fx.sound(p, Fx.vanilla("entity." + type.replace("minecraft:", "") + ".ambient"), 1.0F, 1.0F);
        }
    }

    private static void burst(ServerPlayer p) {
        ServerLevel level = (ServerLevel) p.level();
        for (int i = 0; i < 40; i++) {
            double a = i * 0.55, r = 1.1;
            level.sendParticles(i % 2 == 0 ? ParticleTypes.END_ROD : ParticleTypes.ENCHANT,
                    p.getX() + Math.cos(a) * r, p.getY() + i * 0.06, p.getZ() + Math.sin(a) * r, 2, 0.05, 0.05, 0.05, 0.02);
        }
        level.sendParticles(ParticleTypes.POOF, p.getX(), p.getY() + 1, p.getZ(), 40, 0.4, 0.8, 0.4, 0.1);
        Fx.sound(p, Fx.vanilla("entity.zombie_villager.converted"), 1.0F, 1.4F);
    }

    static void revert(ServerPlayer p) {
        Form form = FORMS.remove(p.getUUID());
        if (form == null) return;
        ServerLevel level = (ServerLevel) p.level();
        if (form.puppet != null) form.puppet.discard();
        if (form.backup != null) {
            var inventory = p.getInventory();
            for (int i = 0; i < inventory.getContainerSize() && i < form.backup.size(); i++) inventory.setItem(i, form.backup.get(i));
            broadcast(level.getServer(), p.getUUID(), p.getUUID());
        }
        String name = p.getName().getString();
        run(level, "clear " + name + " *[minecraft:custom_data~{ramiro_morph:1b}]");
        run(level, "effect clear " + name + " minecraft:invisibility");
        run(level, "team leave " + name);
        if (FLYERS.contains(form.type)) Flight.stop(p);
        ServerPlayNetworking.send(p, new Payloads.Msg(Payloads.PUPPET, -1, 0));
    }

    private static void broadcast(MinecraftServer server, UUID who, UUID skin) {
        PlayerLookup.all(server).forEach(o -> ServerPlayNetworking.send(o, new Payloads.SkinOf(who, skin)));
    }

    static void sync(ServerPlayer p) {
        FORMS.forEach((who, form) -> {
            if (form.skin != null) ServerPlayNetworking.send(p, new Payloads.SkinOf(who, form.skin));
        });
    }

    static void clearAll(MinecraftServer server) {
        run(server.overworld(), "kill @e[tag=ramiro_puppet]");
    }

    static void reset() { FORMS.clear(); }
}
