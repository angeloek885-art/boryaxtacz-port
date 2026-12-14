package ru.angel885.boryaxtacz.bridge;

import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;

public class BagInventoryOps {

    public static ItemStack insert(Inventory inventory, ItemStack input) {
        if (input.isEmpty()) {
            return ItemStack.EMPTY;
        }

        ItemStack remaining = input.copy();

        // Первый проход: дополняем существующие стаки с таким же предметом
        for (int slot = 0; slot < inventory.size(); slot++) {
            if (remaining.isEmpty()) {
                break;
            }

            ItemStack present = inventory.getStack(slot);
            if (!present.isEmpty() && ItemStack.canCombine(present, remaining) && inventory.isValid(slot, remaining)) {
                int limit = Math.min(inventory.getMaxCountPerStack(), present.getMaxCount());
                int moved = Math.min(remaining.getCount(), Math.max(0, limit - present.getCount()));

                if (moved > 0) {
                    present.increment(moved);
                    inventory.setStack(slot, present);
                    remaining.decrement(moved);
                }
            }
        }

        // Второй проход: кладем остаток в пустые слоты
        for (int slot = 0; slot < inventory.size(); slot++) {
            if (remaining.isEmpty()) {
                break;
            }

            ItemStack present = inventory.getStack(slot);
            if (present.isEmpty() && inventory.isValid(slot, remaining)) {
                int limit = Math.min(inventory.getMaxCountPerStack(), remaining.getMaxCount());
                inventory.setStack(slot, remaining.split(limit));
            }
        }

        inventory.markDirty();
        return remaining.isEmpty() ? ItemStack.EMPTY : remaining;
    }
}

