package igentuman.mbtool.integration.ae2;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.menu.locator.ItemMenuHostLocator;
import appeng.menu.locator.MenuLocators;
import appeng.api.networking.crafting.*;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.items.tools.powered.WirelessTerminalItem;
import appeng.integration.modules.curios.CuriosIntegration;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import java.util.function.Consumer;

public class AE2Helper {

    /**
     * Result of an autocrafting request.
     */
    public enum AutocraftResult {
        CALCULATING,         // Crafting plan is being calculated (non-blocking)
        SUBMITTED,           // Crafting job submitted successfully
        NO_PATTERN,          // No crafting pattern exists for this item
        MISSING_INGREDIENTS, // Pattern exists but ingredients are missing
        NO_GRID,             // Cannot connect to ME grid
        CPU_BUSY,            // All crafting CPUs are busy
        ALREADY_REQUESTING,  // Already being crafted by the ME network
        FAILED               // Generic failure
    }

    record GridContext(IGrid grid, ItemMenuHostLocator locator) {}

    static GridContext getPlayerGridContext(ServerPlayer player) {
        return getPlayerGridContext(player, false);
    }

    static GridContext getPlayerGridContext(ServerPlayer player, boolean reportErrors) {
        Consumer<Component> errors = reportErrors ? player::sendOverlayMessage : msg -> {};
        int slots = Math.min(Inventory.SLOT_OFFHAND + 1, player.getInventory().getContainerSize());
        for (int i = 0; i < slots; i++) {
            GridContext context = terminalContext(player, MenuLocators.forInventorySlot(i), errors);
            if (context != null) return context;
        }
        // Use the same capability and slot numbering as AE2's Curios menu locator.
        var curios = player.getCapability(CuriosIntegration.ITEM_HANDLER);
        for (int i = 0; curios != null && i < curios.size(); i++) {
            GridContext context = terminalContext(player, MenuLocators.forCurioSlot(i), errors);
            if (context != null) return context;
        }
        return null;
    }

    private static GridContext terminalContext(ServerPlayer player, ItemMenuHostLocator locator,
                                               Consumer<Component> errors) {
        ItemStack stack = locator.locateItem(player);
        if (!(stack.getItem() instanceof WirelessTerminalItem terminal) || !terminal.hasPower(player, 1, stack)) {
            return null;
        }
        IGrid grid = terminal.getLinkedGrid(stack, player.level(), errors);
        if (grid == null) return null;

        var host = terminal.getMenuHost(player, locator, null);
        var node = host == null ? null : host.getActionableNode();
        return node != null && node.isActive() ? new GridContext(grid, locator) : null;
    }

    public static long getAvailableAmount(ServerPlayer player, Block requiredBlock) {
        IGrid grid = getPlayerGrid(player);
        if (grid == null) return 0;
        KeyCounter stacks = grid.getStorageService().getInventory().getAvailableStacks();
        AEItemKey key = AEItemKey.of(requiredBlock.asItem().getDefaultInstance());
        return stacks.get(key);
    }

    private static IGrid getPlayerGrid(ServerPlayer player) {
        GridContext ctx = getPlayerGridContext(player);
        return ctx != null ? ctx.grid : null;
    }

    public static boolean hasAe2Terminal(ServerPlayer player) {
        return getPlayerGrid(player) != null;
    }

    public static boolean hasEnough(ServerPlayer player, Block requiredBlock, int required) {
        IGrid grid = getPlayerGrid(player);
        if (grid == null) return false;
        KeyCounter stacks = grid.getStorageService().getInventory().getAvailableStacks();
        AEItemKey key = AEItemKey.of(requiredBlock.asItem().getDefaultInstance());
        long stored = stacks.get(key);
        return stored >= required;
    }

    /**
     * Extracts items from the ME network via the player's wireless terminal.
     */
    public static long extractItems(ServerPlayer player, Block block, int amount) {
        IGrid grid = getPlayerGrid(player);
        if (grid == null) return 0;
        MEStorage storage = grid.getStorageService().getInventory();
        AEItemKey key = AEItemKey.of(block.asItem().getDefaultInstance());
        return storage.extract(key, amount, Actionable.MODULATE, IActionSource.ofPlayer(player));
    }

    /**
     * Quick check if a block is craftable via the ME network.
     */
    public static boolean isCraftable(ServerPlayer player, Block block) {
        IGrid grid = getPlayerGrid(player);
        if (grid == null) return false;
        AEItemKey key = AEItemKey.of(block.asItem().getDefaultInstance());
        return grid.getCraftingService().isCraftable(key);
    }

    static boolean isCpuUnavailable(CraftingSubmitErrorCode errorCode) {
        return errorCode == CraftingSubmitErrorCode.CPU_BUSY
                || errorCode == CraftingSubmitErrorCode.CPU_OFFLINE
                || errorCode == CraftingSubmitErrorCode.NO_CPU_FOUND
                || errorCode == CraftingSubmitErrorCode.NO_SUITABLE_CPU_FOUND
                || errorCode == CraftingSubmitErrorCode.CPU_TOO_SMALL;
    }
}
