package igentuman.mbtool.integration.ae2;

import appeng.api.config.Actionable;
import appeng.api.config.FuzzyMode;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.crafting.execution.CraftingCpuLogic;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import igentuman.mbtool.util.ModUtil;
import net.pedroksl.advanced_ae.common.cluster.AdvCraftingCPU;

import java.util.function.LongConsumer;
import java.util.function.LongSupplier;

final class StructureCraftingOutput {
    private StructureCraftingOutput() {}

    static long deliver(ICraftingCPU cpu, AEKey key, long amount) {
        if (cpu instanceof CraftingCPUCluster cluster) return deliver(cluster.craftingLogic, key, amount);
        if (ModUtil.isAdvancedAeLoaded() && cpu instanceof AdvCraftingCPU advanced) {
            var logic = advanced.craftingLogic;
            if (amount <= 0 || !key.matches(logic.getFinalJobOutput())) return 0;
            return deliver(amount, () -> logic.getWaitingFor(key), offered -> logic.insert(key, offered, Actionable.MODULATE));
        }
        return 0;
    }

    static long deliver(CraftingCpuLogic cpu, AEKey key, long amount) {
        if (amount <= 0 || !key.matches(cpu.getFinalJobOutput())) return 0;
        return deliver(amount, () -> cpu.getWaitingFor(key), offered -> cpu.insert(key, offered, Actionable.MODULATE));
    }

    private static long deliver(long amount, LongSupplier waitingFor, LongConsumer insert) {
        long waiting = waitingFor.getAsLong();
        long offered = Math.min(amount, waiting);
        if (offered <= 0) return 0;

        // Standalone jobs can consume the token even when insert returns zero.
        insert.accept(offered);
        return Math.min(offered, Math.max(0, waiting - waitingFor.getAsLong()));
    }

    static void removeStoredTokens(IGrid grid, AEItemKey token) {
        var service = grid.getStorageService();
        var stored = service.getCachedInventory().findFuzzy(token, FuzzyMode.IGNORE_ALL).stream()
                .filter(entry -> entry.getLongValue() > 0)
                .map(entry -> new GenericStack(entry.getKey(), entry.getLongValue()))
                .toList();
        for (GenericStack stack : stored) {
            service.getInventory().extract(stack.what(), stack.amount(), Actionable.MODULATE, IActionSource.empty());
        }
    }
}
