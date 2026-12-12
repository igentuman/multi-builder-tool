package igentuman.mbtool.integration.ae2;

import appeng.api.config.Actionable;
import appeng.api.implementations.menuobjects.ItemMenuHost;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.items.tools.powered.WirelessTerminalItem;
import appeng.menu.locator.ItemMenuHostLocator;
import appeng.menu.locator.MenuLocators;
import igentuman.mbtool.integration.curios.CuriosHelper;
import igentuman.mbtool.util.ModUtil;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public class AE2Helper {

    /**
     * Holds the ME grid reached through a powered, in-range wireless terminal and the terminal's action host.
     * {@code locator} addresses the terminal (player inventory slot or curio slot) so AE2's native crafting
     * confirmation menu can be opened from it.
     */
    record GridContext(IGrid grid, IActionHost actionHost, ItemMenuHostLocator locator) {}

    static @Nullable GridContext getPlayerGridContext(ServerPlayer player) {
        return getPlayerGridContext(player, false);
    }

    /**
     * @param reportErrors when true, AE2's own link errors (unlinked, out of range, ...) are shown on the
     *                     player's action bar; keep false for polling callers.
     */
    static @Nullable GridContext getPlayerGridContext(ServerPlayer player, boolean reportErrors) {
        Consumer<Component> errors = reportErrors ? msg -> player.displayClientMessage(msg, true) : msg -> {};
        // Main inventory, armor and offhand: AE2 can open menus for any of these inventory slots.
        int slots = Math.min(Inventory.SLOT_OFFHAND + 1, player.getInventory().getContainerSize());
        for (int i = 0; i < slots; i++) {
            GridContext context = context(player, player.getInventory().getItem(i), MenuLocators.forInventorySlot(i), false, errors);
            if (context != null) return context;
        }
        if (ModUtil.isCuriosLoaded()) {
            IItemHandler curios = CuriosHelper.getEquippedCuriosHandler(player);
            for (int i = 0; curios != null && i < curios.getSlots(); i++) {
                GridContext context = context(player, curios.getStackInSlot(i), MenuLocators.forCurioSlot(i), true, errors);
                if (context != null) return context;
            }
        }
        return null;
    }

    private static @Nullable GridContext context(ServerPlayer player, ItemStack stack, ItemMenuHostLocator locator, boolean curio,
                                                 Consumer<Component> errors) {
        if (!(stack.getItem() instanceof WirelessTerminalItem terminal) || !terminal.hasPower(player, 1, stack)) return null;
        IGrid grid = terminal.getLinkedGrid(stack, player.level(), errors);
        if (grid == null) return null;
        ItemMenuHost<?> menuHost = terminal.getMenuHost(player, locator, null);
        if (menuHost instanceof IActionHost actionHost) {
            IGridNode node = actionHost.getActionableNode();
            return node != null && node.isActive() ? new GridContext(grid, actionHost, locator) : null;
        }
        // Curio slot indices may not resolve to a menu host; fall back to the grid pivot as action host.
        if (curio && grid.getPivot() != null && grid.getPivot().getOwner() instanceof IActionHost pivotHost) {
            return new GridContext(grid, pivotHost, locator);
        }
        return null;
    }

    private static IGrid getPlayerGrid(ServerPlayer player) {
        GridContext ctx = getPlayerGridContext(player);
        return ctx != null ? ctx.grid() : null;
    }

    public static boolean hasAe2Terminal(ServerPlayer player) {
        return getPlayerGrid(player) != null;
    }

    public static boolean hasEnough(ServerPlayer player, Block requiredBlock, int required) {
        return getAvailableAmount(player, requiredBlock) >= required;
    }

    public static long getAvailableAmount(ServerPlayer player, Block requiredBlock) {
        IGrid grid = getPlayerGrid(player);
        if (grid == null) return 0;
        KeyCounter stacks = grid.getStorageService().getInventory().getAvailableStacks();
        return stacks.get(AEItemKey.of(requiredBlock.asItem()));
    }

    /**
     * Extracts items from the ME network via the player's wireless terminal.
     */
    public static long extractItems(ServerPlayer player, Block block, int amount) {
        IGrid grid = getPlayerGrid(player);
        if (grid == null) return 0;
        MEStorage storage = grid.getStorageService().getInventory();
        return storage.extract(AEItemKey.of(block.asItem()), amount, Actionable.MODULATE, IActionSource.ofPlayer(player));
    }

    /**
     * Quick check if a block is craftable via the ME network.
     */
    public static boolean isCraftable(ServerPlayer player, Block block) {
        IGrid grid = getPlayerGrid(player);
        return grid != null && grid.getCraftingService().isCraftable(AEItemKey.of(block.asItem()));
    }
}
