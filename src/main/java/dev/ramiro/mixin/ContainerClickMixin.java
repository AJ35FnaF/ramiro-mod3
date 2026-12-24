package dev.ramiro.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.ramiro.AbilityBooks;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Runs on client and server: books cannot leave the player's own inventory. */
@Mixin(AbstractContainerMenu.class)
public abstract class ContainerClickMixin {
    @Shadow @Final public NonNullList<Slot> slots;

    @Shadow public abstract ItemStack getCarried();

    @Inject(method = "clicked", at = @At("HEAD"), cancellable = true)
    private void ramiro$keepBooks(CallbackInfo ci,
                                  @Local(argsOnly = true, ordinal = 0) int slotId,
                                  @Local(argsOnly = true, ordinal = 1) int button,
                                  @Local(argsOnly = true) ContainerInput input,
                                  @Local(argsOnly = true) Player player) {
        Slot slot = slotId >= 0 && slotId < slots.size() ? slots.get(slotId) : null;
        boolean carried = AbilityBooks.isBook(getCarried());
        boolean inSlot = slot != null && AbilityBooks.isBook(slot.getItem());
        String action = input.name();
        boolean own = (Object) this == player.inventoryMenu;

        boolean bundle = slot != null && ((inSlot && ramiro$isBundle(getCarried()))
                || (carried && ramiro$isBundle(slot.getItem())));
        boolean leaving;
        if (own) {
            // slots 0-8 are crafting and armor; -999 is outside the window
            leaving = (carried && (slotId == -999 || (slot != null && slotId < 9))) || (inSlot && action.equals("THROW"));
        } else {
            leaving = carried || inSlot || (action.equals("SWAP") && (button >= 0 && button < 9 || button == 40)
                    && AbilityBooks.isBook(player.getInventory().getItem(button)));
        }
        if (leaving || bundle) ci.cancel();
    }

    private static boolean ramiro$isBundle(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().endsWith("bundle");
    }
}
