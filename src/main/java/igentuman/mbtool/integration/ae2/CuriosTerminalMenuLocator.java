package igentuman.mbtool.integration.ae2;

import appeng.helpers.WirelessTerminalMenuHost;
import appeng.items.tools.powered.WirelessTerminalItem;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocator;
import appeng.menu.locator.MenuLocators;
import igentuman.mbtool.integration.curios.CuriosHelper;
import igentuman.mbtool.util.ModUtil;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

public record CuriosTerminalMenuLocator(String identifier, int index) implements MenuLocator {
    public static void register() {
        MenuLocators.register(CuriosTerminalMenuLocator.class,
                (locator, buffer) -> {
                    buffer.writeUtf(locator.identifier());
                    buffer.writeVarInt(locator.index());
                }, buffer -> new CuriosTerminalMenuLocator(buffer.readUtf(), buffer.readVarInt()));
    }

    @Override
    public <T> T locate(Player player, Class<T> hostType) {
        if (!ModUtil.isCuriosLoaded()) return null;
        ItemStack stack = CuriosHelper.getEquippedStack(player, identifier, index);
        if (stack.isEmpty() || !(stack.getItem() instanceof WirelessTerminalItem terminal)) return null;
        var host = new WirelessTerminalMenuHost(player, null, stack,
                (p, submenu) -> MenuOpener.returnTo(terminal.getMenuType(), p, this)) {
            @Override
            public boolean onBroadcastChanges(AbstractContainerMenu menu) {
                return CuriosHelper.getEquippedStack(player, identifier, index) == stack
                        && super.onBroadcastChanges(menu);
            }
        };
        return hostType.isInstance(host) ? hostType.cast(host) : null;
    }
}
