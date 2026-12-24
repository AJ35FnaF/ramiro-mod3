package dev.ramiro;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** Temporary scorch mark: a flat vanilla item_display, faded in three stages. Driven by commands to avoid private APIs. */
public final class Shadows {
    private static final class Shadow {
        final String tag, shape;
        final ServerLevel level;
        int age;
        Shadow(String tag, String shape, ServerLevel level) { this.tag = tag; this.shape = shape; this.level = level; }
    }

    private static final List<Shadow> ACTIVE = new ArrayList<>();

    private static String item(String shape) {
        return "item:{id:\"minecraft:paper\",count:1,components:{\"minecraft:item_model\":\"ramiro:shadow_" + shape + "\"}}";
    }

    private static void run(MinecraftServer server, ServerLevel level, String command) {
        server.getCommands().performPrefixedCommand(
                server.createCommandSourceStack().withLevel(level).withSuppressedOutput(), command);
    }

    static void spawn(ServerLevel level, LivingEntity t) {
        Vec3 from = t.position().add(0, 0.5, 0);
        Vec3 ground = level.clip(new ClipContext(from, from.add(0, -8, 0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, t)).getLocation();
        String tag = "ramiro_shadow_" + UUID.randomUUID().toString().substring(0, 8);
        // one generic soft round shadow for everything
        String shape = "c";
        float sx = Math.max(1.4F, Math.max(t.getBbWidth() * 2.6F, t.getBbHeight() * 1.0F)), sz = sx;
        run(level.getServer(), level, String.format(Locale.ROOT,
                "summon minecraft:item_display %.3f %.3f %.3f {Tags:[\"ramiro_shadow\",\"%s\"],Rotation:[%.1ff,0f],%s,"
                        + "transformation:{translation:[0f,0f,0f],scale:[%.2ff,1f,%.2ff],"
                        + "left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f]}}",
                ground.x, ground.y + 0.02, ground.z, tag, t.getYRot(), item(shape + 0), sx, sz));
        ACTIVE.add(new Shadow(tag, shape, level));
    }

    static void tick(MinecraftServer server) {
        ACTIVE.removeIf(s -> {
            s.age++;
            String selector = "@e[type=minecraft:item_display,tag=" + s.tag + ",limit=1]";
            if (s.age == 80 || s.age == 110)
                run(server, s.level, "data merge entity " + selector + " {" + item(s.shape + (s.age == 80 ? 1 : 2)) + "}");
            if (s.age < 140) return false;
            run(server, s.level, "kill " + selector);
            return true;
        });
    }

    /** Removes leftovers from a restart (loaded chunks only). */
    static void clearAll(MinecraftServer server) {
        run(server, server.overworld(), "kill @e[type=minecraft:item_display,tag=ramiro_shadow]");
    }

    static void reset() {
        ACTIVE.clear();
    }
}
