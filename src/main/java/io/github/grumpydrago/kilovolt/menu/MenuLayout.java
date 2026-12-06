package io.github.grumpydrago.kilovolt.menu;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Shared bits of KiloVolt's menus: the player's inventory and shift-clicking. */
final class MenuLayout {
    private MenuLayout() {}

    /** Adds the 27 + 9 player slots with the top-left at ({@code x}, {@code y}). */
    static void playerInventory(java.util.function.Consumer<Slot> add, Inventory inv, int x, int y) {
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                add.accept(new Slot(inv, col + row * 9 + 9, x + col * 18, y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            add.accept(new Slot(inv, col, x + col * 18, y + 58));
        }
    }

    /**
     * Shift-click: from the machine's {@code own} slots to the player, or from the player into the machine's
     * slots that take it (vanilla's moveItemStackTo honours {@code mayPlace}).
     */
    static ItemStack quickMove(AbstractContainerMenu menu, Player player, Mover mover, int index, int own) {
        Slot slot = menu.slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        int total = menu.slots.size();
        if (index < own) {
            if (!mover.move(stack, own, total, true)) {
                return ItemStack.EMPTY;
            }
        } else if (!mover.move(stack, 0, own, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (stack.getCount() == copy.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(player, stack);
        return copy;
    }

    /** {@code AbstractContainerMenu.moveItemStackTo}, which is protected. */
    interface Mover {
        boolean move(ItemStack stack, int from, int to, boolean reverse);
    }
}
