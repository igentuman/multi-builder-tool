package igentuman.mbtool.integration.nc;

import igentuman.nc.block.turbine.TurbineBladeBlock;
import igentuman.nc.block.turbine.TurbineRotorBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Map;

public final class TurbinePlacement {
    private TurbinePlacement() {}

    public static BlockState attachment(BlockPos pos, Map<BlockPos, BlockState> placements, BlockState fallback) {
        if (!(placements.get(pos).getBlock() instanceof TurbineBladeBlock)) return fallback;

        BlockState attachment = fallback;
        for (Direction direction : Direction.values()) {
            BlockState neighbor = placements.get(pos.relative(direction));
            if (neighbor == null) continue;
            if (neighbor.getBlock() instanceof TurbineRotorBlock) return neighbor;
            if (neighbor.getBlock() instanceof TurbineBladeBlock) attachment = neighbor;
        }
        return attachment;
    }
}
