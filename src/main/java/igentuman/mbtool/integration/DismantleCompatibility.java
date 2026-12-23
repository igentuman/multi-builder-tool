package igentuman.mbtool.integration;

import igentuman.mbtool.integration.ie.IEDismantleCompatibility;
import igentuman.mbtool.integration.woot.WootDismantleCompatibility;
import igentuman.mbtool.util.ModUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;

import java.util.Map;
import java.util.Set;

public final class DismantleCompatibility {
    private static final Set<String> WOOT_CELLS = Set.of(
            "copper_cell", "iron_cell", "gold_cell", "diamond_cell", "netherite_cell");

    private DismantleCompatibility() {}

    public static BlockState getFormedPartMaterial(Level level, BlockPos pos) {
        return ModList.get() != null && ModUtil.isIeLoaded()
                ? IEDismantleCompatibility.getFormedPartMaterial(level, pos) : null;
    }

    public static Map<BlockPos, BlockState> getRestoredBlocks(Level level, BlockPos pos) {
        return ModList.get() != null && ModUtil.isIeLoaded()
                ? IEDismantleCompatibility.getRestoredBlocks(level, pos) : Map.of();
    }

    public static boolean areWootCells(Block original, Block current) {
        var originalId = BuiltInRegistries.BLOCK.getKey(original);
        var currentId = BuiltInRegistries.BLOCK.getKey(current);
        return originalId.getNamespace().equals("woot_revived") && currentId.getNamespace().equals("woot_revived")
                && WOOT_CELLS.contains(originalId.getPath()) && WOOT_CELLS.contains(currentId.getPath());
    }

    public static Set<BlockPos> getAttachedSpawners(Level level, BlockPos heart, BlockState state) {
        var mods = ModList.get();
        return mods != null && mods.isLoaded("woot_revived")
                ? WootDismantleCompatibility.getAttachedSpawners(level, heart, state) : Set.of();
    }
}
