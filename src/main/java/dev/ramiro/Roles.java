package dev.ramiro;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import java.util.UUID;
import java.util.function.Predicate;

/** Role check usable from common mixins on both sides. */
public final class Roles {
    public static Predicate<UUID> clientCheck = id -> false;

    public static boolean isRamiro(Entity entity) {
        if (entity instanceof ServerPlayer p) return RoleState.get(p.level().getServer()).has(p.getUUID());
        return entity instanceof Player && entity.level().isClientSide() && clientCheck.test(entity.getUUID());
    }
}
