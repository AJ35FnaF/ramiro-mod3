package dev.ramiro;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Double max health. Food and sprint rules live in ExhaustionMixin and SprintMixin. */
public final class Stats {
    static void apply(ServerPlayer p, boolean ramiro) {
        AttributeInstance health = p.getAttribute(Attributes.MAX_HEALTH);
        if (health == null) return;
        var id = RamiroMod.id("double_health");
        boolean has = health.hasModifier(id);
        if (ramiro && !has) {
            health.addPermanentModifier(new AttributeModifier(id, 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            p.setHealth(p.getMaxHealth());
        } else if (!ramiro && has) {
            health.removeModifier(id);
            p.setHealth(Math.min(p.getHealth(), p.getMaxHealth()));
        }
    }
}
