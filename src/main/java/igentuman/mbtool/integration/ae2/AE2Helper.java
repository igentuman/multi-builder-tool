package igentuman.mbtool.integration.ae2;

import appeng.api.config.Actionable;
import appeng.api.implementations.menuobjects.ItemMenuHost;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.*;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.items.tools.powered.WirelessTerminalItem;
import appeng.menu.locator.MenuLocator;
import appeng.menu.locator.MenuLocators;
import igentuman.mbtool.integration.curios.CuriosHelper;
import igentuman.mbtool.util.ModUtil;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;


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

    record GridContext(IGrid grid, IActionHost actionHost, MenuLocator locator) {}

    static GridContext getPlayerGridContext(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack itemStack = player.getInventory().getItem(i);
            if (itemStack.getItem() instanceof WirelessTerminalItem terminal && terminal.hasPower(player, 1, itemStack)) {
                IGrid grid = terminal.getLinkedGrid(itemStack, player.level(), player);
                if (grid != null) {
                    ItemMenuHost menuHost = terminal.getMenuHost(player, i, itemStack, null);
                    if (menuHost instanceof IActionHost actionHost) {
                        var node = actionHost.getActionableNode();
                        if (node != null && node.isActive()) return new GridContext(grid, actionHost, MenuLocators.forInventorySlot(i));
                    }
                }
            }
        }
        if (ModUtil.isCuriosLoaded()) {
            for (var slot : CuriosHelper.getEquippedSlots(player)) {
                ItemStack itemStack = slot.stack();
                if (itemStack.getItem() instanceof WirelessTerminalItem terminal && terminal.hasPower(player, 1, itemStack)) {
                    IGrid grid = terminal.getLinkedGrid(itemStack, player.level(), player);
                    if (grid != null) {
                        var locator = new CuriosTerminalMenuLocator(slot.identifier(), slot.index());
                        ItemMenuHost menuHost = locator.locate(player, ItemMenuHost.class);
                        if (menuHost instanceof IActionHost actionHost) {
                            var node = actionHost.getActionableNode();
                            if (node != null && node.isActive()) return new GridContext(grid, actionHost, locator);
                        }
                    }
                }
            }
        }
        return null;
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

    public static long getAvailableAmount(ServerPlayer player, Block requiredBlock) {
        IGrid grid = getPlayerGrid(player);
        if (grid == null) return 0;
        KeyCounter stacks = grid.getStorageService().getInventory().getAvailableStacks();
        AEItemKey key = AEItemKey.of(requiredBlock.asItem().getDefaultInstance());
        return stacks.get(key);
    }

    public static long extractItems(ServerPlayer player, Block block, int amount) {
        IGrid grid = getPlayerGrid(player);
        if (grid == null) return 0;
        MEStorage storage = grid.getStorageService().getInventory();
        AEItemKey key = AEItemKey.of(block.asItem().getDefaultInstance());
        return storage.extract(key, amount, Actionable.MODULATE, IActionSource.ofPlayer(player));
    }

    public static boolean isCraftable(ServerPlayer player, Block block) {
        IGrid grid = getPlayerGrid(player);
        if (grid == null) return false;
        AEItemKey key = AEItemKey.of(block.asItem().getDefaultInstance());
        return grid.getCraftingService().isCraftable(key);
    }

    public static AutocraftResult startCraftingCalculation(ServerPlayer player, Block block, int amount) {
        return CraftingJobTracker.request(player, block, amount, "");
    }

    static boolean isCpuUnavailable(CraftingSubmitErrorCode errorCode) {
        return errorCode == CraftingSubmitErrorCode.CPU_BUSY
                || errorCode == CraftingSubmitErrorCode.CPU_OFFLINE
                || errorCode == CraftingSubmitErrorCode.NO_CPU_FOUND
                || errorCode == CraftingSubmitErrorCode.NO_SUITABLE_CPU_FOUND
                || errorCode == CraftingSubmitErrorCode.CPU_TOO_SMALL;
    }
}
