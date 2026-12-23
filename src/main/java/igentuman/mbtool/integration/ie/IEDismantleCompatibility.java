package igentuman.mbtool.integration.ie;

import blusunrize.immersiveengineering.api.multiblocks.blocks.logic.IMultiblockBE;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.LinkedHashMap;
import java.util.Map;

public final class IEDismantleCompatibility {
    private IEDismantleCompatibility() {}

    public static BlockState getFormedPartMaterial(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof IMultiblockBE<?> part
                ? part.getHelper().getOriginalBlock(level) : null;
    }

    public static Map<BlockPos, BlockState> getRestoredBlocks(Level level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof IMultiblockBE<?> part)) return Map.of();
        var helper = part.getHelper();
        var context = helper.getContext();
        if (context == null) return Map.of();

        var multiblockLevel = context.getLevel();
        Map<BlockPos, BlockState> restored = new LinkedHashMap<>();
        for (var block : helper.getMultiblock().getStructure().apply(level)) {
            BlockPos worldPos = multiblockLevel.toAbsolute(block.pos()).immutable();
            if (block.state().isAir()) {
                if (!level.getBlockState(worldPos).isAir()) return Map.of();
                restored.put(worldPos, block.state());
            } else {
                // Disassembly writes the template even if someone has replaced a formed part.
                if (!(level.getBlockEntity(worldPos) instanceof IMultiblockBE<?> other)
                        || other.getHelper().getContext() != context) return Map.of();
                restored.put(worldPos, other.getHelper().getOriginalBlock(level));
            }
        }
        return restored;
    }
}
