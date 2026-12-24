package dev.ramiro;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.*;

public final class Exams {
    private static final Map<UUID, Exam> ACTIVE = new HashMap<>();
    private static final Random RANDOM = new Random();

    private static final class Exam {
        final UUID caster;
        final int difficulty = RANDOM.nextInt(4);
        MathProblems.Problem problem;
        int age, answeredAt = -20;
        Exam(UUID caster) { this.caster = caster; }
    }

    static boolean start(ServerPlayer caster, ServerPlayer victim) {
        if (ACTIVE.containsKey(victim.getUUID()) || Roles.isRamiro(victim)) return false;
        Exam exam = new Exam(caster.getUUID());
        ACTIVE.put(victim.getUUID(), exam);
        victim.closeContainer();
        ask(victim, exam);
        Fx.sound(victim, Fx.vanilla("block.bell.use"), 1.0F, 1.4F);
        return true;
    }

    private static void ask(ServerPlayer p, Exam exam) {
        exam.problem = MathProblems.next(exam.difficulty, RANDOM);
        ServerPlayNetworking.send(p, new Payloads.Question(exam.difficulty, exam.problem.text));
    }

    private static void hurt(ServerPlayer p, Exam exam, float amount) {
        ServerLevel level = (ServerLevel) p.level();
        p.hurtServer(level, Abilities.source(level, Abilities.EXAM,
                level.getServer().getPlayerList().getPlayer(exam.caster)), amount);
    }

    static void answer(ServerPlayer p, String text) {
        Exam exam = ACTIVE.get(p.getUUID());
        if (exam == null || !p.isAlive() || exam.age - exam.answeredAt < 10) return;
        long value;
        try {
            value = Long.parseLong(text.trim());
        } catch (NumberFormatException e) {
            return; // not a number: no penalty
        }
        exam.answeredAt = exam.age;
        if (value == exam.problem.answer) {
            ACTIVE.remove(p.getUUID());
            p.setHealth(p.getMaxHealth());
            reward(p);
            ServerPlayNetworking.send(p, new Payloads.Question(0, ""));
            ServerPlayNetworking.send(p, new Payloads.Effect(Payloads.CORRECT, 30));
            Fx.sound(p, Fx.vanilla("entity.player.levelup"), 1.0F, 1.2F);
        } else {
            hurt(p, exam, 2.0F);
            ServerPlayNetworking.send(p, new Payloads.Effect(Payloads.WRONG, 20));
            Fx.sound(p, Fx.vanilla("entity.villager.no"), 1.0F, 0.8F);
            if (p.isAlive()) ask(p, exam);
        }
    }

    private static void reward(ServerPlayer p) {
        ServerLevel level = (ServerLevel) p.level();
        for (int attempt = 0; attempt < 50; attempt++) {
            var holder = BuiltInRegistries.ITEM.getRandom(level.getRandom());
            if (holder.isEmpty()) return;
            Item item = holder.get().value();
            String id = BuiltInRegistries.ITEM.getKey(item).toString();
            // no air, ability books or operator-only items
            if (id.equals("minecraft:air") || id.equals("minecraft:light") || id.startsWith("ramiro:") || id.matches(
                    ".*(command_block|structure_|jigsaw|barrier|debug_stick|knowledge_book|test_).*")
                    || !item.isEnabled(level.enabledFeatures())) continue;
            ItemStack stack = new ItemStack(item);
            if (!p.getInventory().add(stack))
                level.addFreshEntity(new ItemEntity(level, p.getX(), p.getY(), p.getZ(), stack));
            return;
        }
    }

    static void tick(MinecraftServer server) {
        for (UUID id : List.copyOf(ACTIVE.keySet())) {
            Exam exam = ACTIVE.get(id);
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null || !p.isAlive()) {
                ACTIVE.remove(id);
                if (p != null) ServerPlayNetworking.send(p, new Payloads.Question(0, ""));
                continue;
            }
            if (++exam.age % 20 == 0) hurt(p, exam, 0.25F);
        }
    }

    static void reset() {
        ACTIVE.clear();
    }
}
