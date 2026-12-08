package igentuman.mbtool.integration.curios;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.ArrayList;
import java.util.List;

public class CuriosHelper {

    public record EquippedSlot(String identifier, int index, ItemStack stack) {}

    public static List<EquippedSlot> getEquippedSlots(Player player) {
        List<EquippedSlot> slots = new ArrayList<>();
        CuriosApi.getCuriosInventory(player).ifPresent(inventory ->
                inventory.getCurios().forEach((identifier, handler) -> {
                    var stacks = handler.getStacks();
                    for (int i = 0; i < stacks.getSlots(); i++) {
                        ItemStack stack = stacks.getStackInSlot(i);
                        if (!stack.isEmpty()) slots.add(new EquippedSlot(identifier, i, stack));
                    }
                }));
        return slots;
    }

    public static ItemStack getEquippedStack(Player player, String identifier, int index) {
        if (index < 0) return ItemStack.EMPTY;
        return CuriosApi.getCuriosInventory(player).map(inventory ->
                inventory.getStacksHandler(identifier).map(handler -> {
                    var stacks = handler.getStacks();
                    return index < stacks.getSlots() ? stacks.getStackInSlot(index) : ItemStack.EMPTY;
                }).orElse(ItemStack.EMPTY)).orElse(ItemStack.EMPTY);
    }

    /**
     * Returns the combined equipped curios inventory as an IItemHandler, or null if unavailable.
     */
    public static IItemHandler getEquippedCuriosHandler(Player player) {
        return CuriosApi.getCuriosInventory(player)
                .map(handler -> handler.getEquippedCurios())
                .orElse(null);
    }

    /**
     * Collects all non-empty ItemStacks from the player's equipped curios slots.
     */
    public static List<ItemStack> getEquippedCuriosItems(Player player) {
        List<ItemStack> items = new ArrayList<>();
        IItemHandler handler = getEquippedCuriosHandler(player);
        if (handler != null) {
            for (int i = 0; i < handler.getSlots(); i++) {
                ItemStack stack = handler.getStackInSlot(i);
                if (!stack.isEmpty()) {
                    items.add(stack);
                }
            }
        }
        return items;
    }
}
