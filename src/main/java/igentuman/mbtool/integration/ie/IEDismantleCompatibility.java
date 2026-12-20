package igentuman.mbtool.integration.ie;

import blusunrize.immersiveengineering.api.multiblocks.blocks.logic.IMultiblockBE;
import igentuman.mbtool.integration.DismantleCompatibility.FormedPart;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.LinkedHashMap;
import java.util.Map;

public final class IEDismantleCompatibility {
    private IEDismantleCompatibility() {}

    public static FormedPart getFormedPart(Level level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof IMultiblockBE<?> part)) return null;
        var helper = part.getHelper();
        BlockState original = helper.getOriginalBlock(level);
        var context = helper.getContext();
        // An orphaned dummy cannot be dismantled through the normal IE callback safely.
        if (context == null) return new FormedPart(original, Map.of());
        var multiblockLevel = context.getLevel();
        Map<BlockPos, BlockState> restored = new LinkedHashMap<>();
        for (var block : helper.getMultiblock().getStructure().apply(level)) {
            restored.put(multiblockLevel.toAbsolute(block.pos()).immutable(), block.state());
        }
        return new FormedPart(original, Map.copyOf(restored));
    }
}
