package igentuman.mbtool.integration;

import igentuman.mbtool.integration.ie.IEDismantleCompatibility;
import igentuman.mbtool.integration.woot.WootDismantleCompatibility;
import igentuman.mbtool.util.ModUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Map;
import java.util.Set;

/** Optional integrations are loaded only when their owning mod is present. */
public final class DismantleCompatibility {
    private static final Set<String> WOOT_CELLS = Set.of("copper_cell", "iron_cell", "gold_cell", "diamond_cell", "netherite_cell");
    private DismantleCompatibility() {}

    public record FormedPart(BlockState originalState, Map<BlockPos, BlockState> restoredBlocks) {}

    public static FormedPart getFormedPart(Level level, BlockPos pos) {
        return ModList.get() != null && ModUtil.isIeLoaded()
                ? IEDismantleCompatibility.getFormedPart(level, pos) : null;
    }

    public static boolean areWootCells(BlockState original, BlockState current) {
        return areWootCellIds(ForgeRegistries.BLOCKS.getKey(original.getBlock()), ForgeRegistries.BLOCKS.getKey(current.getBlock()));
    }

    static boolean areWootCellIds(ResourceLocation original, ResourceLocation current) {
        return original != null && current != null
                && original.getNamespace().equals("woot_revived") && current.getNamespace().equals("woot_revived")
                && WOOT_CELLS.contains(original.getPath()) && WOOT_CELLS.contains(current.getPath());
    }

    public static Set<BlockPos> getAttachedSpawners(Level level, BlockPos heart, BlockState state) {
        return ModList.get() != null && ModList.get().isLoaded("woot_revived")
                ? WootDismantleCompatibility.getAttachedSpawners(level, heart, state) : Set.of();
    }
}
