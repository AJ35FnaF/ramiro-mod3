package dev.ramiro;

import net.minecraft.world.item.Item;

public class AbilityBook extends Item {
    public final Ability ability;

    public AbilityBook(Ability ability, Item.Properties properties) {
        super(properties);
        this.ability = ability;
    }

    /** Keeps books out of bundles and shulker boxes. */
    public boolean canFitInsideContainerItems() {
        return false;
    }
}
