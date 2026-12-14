package ru.angel885.boryaxtacz.bridge;

import cn.sh1rocu.tacz.util.itemhandler.IItemHandler;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;

public class BagItemHandler implements IItemHandler {
    private final Inventory inventory;

    public BagItemHandler(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public int getSlots() {
        return this.inventory.size();
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        if (!this.validSlot(slot)) {
            return ItemStack.EMPTY;
        }
        return this.inventory.getStack(slot).copy();
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (!this.validSlot(slot) || stack.isEmpty() || !this.inventory.isValid(slot, stack)) {
            return stack;
        }

        ItemStack present = this.inventory.getStack(slot);
        int limit = Math.min(this.getSlotLimit(slot), stack.getMaxCount());

        if (present.isEmpty()) {
            int moved = Math.min(stack.getCount(), limit);
            if (moved <= 0) {
                return stack;
            }
            if (!simulate) {
                this.inventory.setStack(slot, stack.copyWithCount(moved));
                this.inventory.markDirty();
            }
            int left = stack.getCount() - moved;
            return left <= 0 ? ItemStack.EMPTY : stack.copyWithCount(left);
        }

        if (!ItemStack.canCombine(present, stack)) {
            return stack;
        }

        int moved = Math.min(stack.getCount(), limit - present.getCount());
        if (moved <= 0) {
            return stack;
        }

        if (!simulate) {
            present.increment(moved);
            this.inventory.setStack(slot, present);
            this.inventory.markDirty();
        }

        int left = stack.getCount() - moved;
        return left <= 0 ? ItemStack.EMPTY : stack.copyWithCount(left);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (!this.validSlot(slot) || amount <= 0) {
            return ItemStack.EMPTY;
        }

        ItemStack present = this.inventory.getStack(slot);
        if (present.isEmpty()) {
            return ItemStack.EMPTY;
        }

        int extractedCount = Math.min(present.getCount(), amount);
        ItemStack extracted = present.copyWithCount(extractedCount);

        if (!simulate) {
            present.decrement(extractedCount);
            if (present.isEmpty()) {
                this.inventory.setStack(slot, ItemStack.EMPTY);
            } else {
                this.inventory.setStack(slot, present);
            }
            this.inventory.markDirty();
        }

        return extracted;
    }

    @Override
    public int getSlotLimit(int slot) {
        if (!this.validSlot(slot)) {
            return 0;
        }
        return this.inventory.getMaxCountPerStack();
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return this.validSlot(slot) && !stack.isEmpty() && this.inventory.isValid(slot, stack);
    }

    private boolean validSlot(int slot) {
        return slot >= 0 && slot < this.inventory.size();
    }
}

