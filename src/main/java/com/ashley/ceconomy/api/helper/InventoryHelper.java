package com.ashley.ceconomy.api.helper;

import com.ashley.ceconomy.main.CEconomyMain;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;

/** Use this class to help with Containers in Forge. */
public class InventoryHelper {

    private static int insertionSlots(Container inventory) {
        return inventory instanceof Inventory ? 36 : inventory.getContainerSize();
    }

    /** Counts the number of items of a specific type in a Container. */
    public static int countItems(Container inventory, Item item) {
        return countItems(inventory, new ItemStack(item), false);
    }

    /** Counts the number of matching ItemStacks in a Container. */
    public static int countItems(Container inventory, ItemStack stack) {
        return countItems(inventory, stack, true);
    }

    private static int countItems(Container inventory, ItemStack stack, boolean compareNBT) {
        int count = 0;
        if (CEconomyMain.isDebugMode()) {
            System.out.println("[DEBUG] Counting items for: " + stack + " | Compare NBT: " + compareNBT);
        }
        for (int slotIndex = 0; slotIndex < inventory.getContainerSize(); slotIndex++) {
            ItemStack stackInSlot = inventory.getItem(slotIndex);
            if (CEconomyMain.isDebugMode()) {
                System.out.println("[DEBUG] Checking slot " + slotIndex + ": " + stackInSlot);
            }
            if (!ItemStack.isSameItem(stackInSlot, stack)) {
                if (CEconomyMain.isDebugMode()) {
                    System.out.println("[DEBUG] Item mismatch in slot " + slotIndex + ": " +
                            "Stack in Slot = " + stackInSlot + " | Expected = " + stack);
                }
                continue;
            }

            if (compareNBT) {
                if (stackInSlot.getComponents().isEmpty() && stack.getComponents().isEmpty()) {
                    if (CEconomyMain.isDebugMode()) {
                        System.out.println("[DEBUG] Both stacks have no components. Counting items in slot " + slotIndex);
                    }
                } else if (!stackInSlot.getComponents().equals(stack.getComponents())) {
                    if (CEconomyMain.isDebugMode()) {
                        System.out.println("[DEBUG] Component mismatch in slot " + slotIndex + ": " +
                                "Components in Slot = " + stackInSlot.getComponents() +
                                " | Expected = " + stack.getComponents());
                    }
                    continue;
                }
            }


            count += stackInSlot.getCount();
            if (CEconomyMain.isDebugMode()) {
                System.out.println("[DEBUG] Count so far: " + count);
            }
        }
        if (CEconomyMain.isDebugMode()) {
            System.out.println("[DEBUG] Total count for " + stack + ": " + count);
        }
        return count;
    }


    /** Calculates the available space for a specific Item in a Container. */
    public static int calculateFittingSpace(Container inventory, Item item) {
        return calculateFittingSpace(inventory, new ItemStack(item), false);
    }

    /** Calculates the available space for a specific ItemStack in a Container. */
    private static int calculateFittingSpace(Container inventory, ItemStack stack, boolean compareNBT) {
        int fittingSpace = 0;

        for (int slotIndex = 0; slotIndex < insertionSlots(inventory); slotIndex++) {
            ItemStack stackInSlot = inventory.getItem(slotIndex);

            if (stackInSlot.isEmpty()) {
                fittingSpace += stack.getMaxStackSize();
            } else if (ItemStack.isSameItem(stackInSlot, stack)) {
                if (compareNBT && (!stackInSlot.getComponents().equals(stack.getComponents()))) {
                    continue;
                }

                fittingSpace += stack.getMaxStackSize() - stackInSlot.getCount();
            }
        }

        return fittingSpace;
    }

    /** Consumes a specific amount of items from a Container. */
    public static void consumeItems(Container inventory, ItemStack stack, int amount) {
        consumeItems(inventory, stack, amount, true);
    }

    /** Consumes a specific amount of items from a Container. */
    private static void consumeItems(Container inventory, ItemStack stack, int amount, boolean compareNBT) {
        int amountLeft = amount;
        boolean changed = false;
        if (CEconomyMain.isDebugMode()) {
            System.out.println("[DEBUG] Consuming " + amount + " of " + stack);
        }
        for (int slotIndex = 0; slotIndex < inventory.getContainerSize(); slotIndex++) {
            if (amountLeft <= 0) break;

            ItemStack stackInSlot = inventory.getItem(slotIndex);
            if (CEconomyMain.isDebugMode()) {
                System.out.println("[DEBUG] Slot " + slotIndex + ": " + stackInSlot);
            }
            if (!ItemStack.isSameItem(stackInSlot, stack)) {
                if (CEconomyMain.isDebugMode()) {
                    System.out.println("[DEBUG] Item mismatch: " + stackInSlot + " vs " + stack);
                }
                continue;
            }

            if (compareNBT) {
                if (stackInSlot.getComponents().isEmpty() && stack.getComponents().isEmpty()) {
                    if (CEconomyMain.isDebugMode()) {
                        System.out.println("[DEBUG] Both stacks have no components. Consuming items.");
                    }
                } else if (!stackInSlot.getComponents().equals(stack.getComponents())) {
                    if (CEconomyMain.isDebugMode()) {
                        System.out.println("[DEBUG] Component mismatch: " + stackInSlot.getComponents() +
                                " vs " + stack.getComponents());
                    }
                    continue;
                }
            }


            if (amountLeft >= stackInSlot.getCount()) {
                amountLeft -= stackInSlot.getCount();
                inventory.setItem(slotIndex, ItemStack.EMPTY);
                changed = true;
                if (CEconomyMain.isDebugMode()) {
                    System.out.println("[DEBUG] Slot " + slotIndex + " emptied. Remaining: " + amountLeft);
                }
            } else {
                stackInSlot.shrink(amountLeft);
                changed = true;
                if (CEconomyMain.isDebugMode()) {
                    System.out.println("[DEBUG] Slot " + slotIndex + " shrunk by " + amountLeft);
                }
                amountLeft = 0;
            }
        }

        if (amountLeft > 0) {
            if (CEconomyMain.isDebugMode()) {
                System.out.println("[DEBUG] WARNING: Not enough items consumed. Remaining: " + amountLeft);
            }
        }
        if (changed) {
            inventory.setChanged();
        }
    }


    /** Inserts an ItemStack into a Container. */
    public static void insertItem(Container inventory, ItemStack stack, int amount) {
        int amountLeft = amount;
        boolean changed = false;

        for (int slotIndex = 0; slotIndex < insertionSlots(inventory); slotIndex++) {
            if (amountLeft <= 0) break;

            ItemStack stackInSlot = inventory.getItem(slotIndex);

            if (stackInSlot.isEmpty()) {
                ItemStack newStack = stack.copy();
                newStack.setCount(Math.min(stack.getMaxStackSize(), amountLeft));
                inventory.setItem(slotIndex, newStack);
                amountLeft -= newStack.getCount();
                changed = true;
            } else if (ItemStack.isSameItemSameComponents(stackInSlot, stack)) {
                int space = stackInSlot.getMaxStackSize() - stackInSlot.getCount();
                int toAdd = Math.min(space, amountLeft);
                stackInSlot.grow(toAdd);
                amountLeft -= toAdd;
                changed |= toAdd > 0;
            }
        }
        if (changed) {
            inventory.setChanged();
        }
    }

    /** Checks if a specific ItemStack can be inserted into a Container. */
    public static boolean canInsertItem(Container inventory, ItemStack stack, int amount) {
        return calculateFittingSpace(inventory, stack, true) >= amount;
    }
}
