package dev.ramiro;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.*;

/**
 * Server-side invariant: a Ramiro holds exactly one of each book in their own inventory,
 * nobody else holds any, and a book found anywhere else is destroyed.
 */
public final class AbilityBooks {
    private static final Map<Ability, Item> ITEMS = new EnumMap<>(Ability.class);
    private static final List<ItemEntity> STRAYS = new ArrayList<>();

    static void register() {
        for (Ability ability : Ability.values()) {
            var id = RamiroMod.id("book_" + ability.id());
            var key = ResourceKey.create(Registries.ITEM, id);
            Item item = new AbilityBook(ability, new Item.Properties().setId(key).stacksTo(1)
                    .component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true));
            Registry.register(BuiltInRegistries.ITEM, key, item);
            ITEMS.put(ability, item);
        }
    }

    public static ItemStack stack(Ability ability) {
        return new ItemStack(ITEMS.get(ability));
    }

    public static boolean isBook(ItemStack stack) {
        return stack.getItem() instanceof AbilityBook;
    }

    static void reconcile(ServerPlayer player, boolean ramiro) {
        if (!player.isAlive()) return;
        Inventory inventory = player.getInventory();
        boolean keep = ramiro && !Loadout.menuMode(player.getUUID()); // menu mode needs no books
        Set<Ability> seen = EnumSet.noneOf(Ability.class);
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (inventory.getItem(i).getItem() instanceof AbilityBook book && (!keep || !seen.add(book.ability)))
                inventory.setItem(i, ItemStack.EMPTY);
        }
        if (player.containerMenu.getCarried().getItem() instanceof AbilityBook book && (!keep || !seen.add(book.ability)))
            player.containerMenu.setCarried(ItemStack.EMPTY);
        for (Slot slot : player.containerMenu.slots) {
            if (slot.container != inventory && isBook(slot.getItem())) slot.set(ItemStack.EMPTY);
        }
        if (!keep) return;
        for (Ability ability : Ability.values()) {
            if (!seen.contains(ability) && !inventory.add(stack(ability))) makeRoom(player, ability);
        }
    }

    /** Full inventory: drop one ordinary stack at the player's feet, so nothing is lost. */
    private static void makeRoom(ServerPlayer player, Ability ability) {
        Inventory inventory = player.getInventory();
        for (int i = 35; i >= 0; i--) {
            ItemStack old = inventory.getItem(i);
            if (isBook(old)) continue;
            player.level().addFreshEntity(new ItemEntity(player.level(), player.getX(), player.getY(), player.getZ(), old.copy()));
            inventory.setItem(i, stack(ability));
            return;
        }
    }

    static void onEntityLoad(net.minecraft.world.entity.Entity entity, ServerLevel level) {
        if (entity instanceof ItemEntity item && isBook(item.getItem())) STRAYS.add(item);
    }

    static void tickStrays() {
        STRAYS.forEach(ItemEntity::discard);
        STRAYS.clear();
    }
}
