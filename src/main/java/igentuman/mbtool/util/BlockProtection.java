package igentuman.mbtool.util;

import igentuman.mbtool.integration.nc.TurbinePlacement;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.Event;

import java.util.Map;

final class BlockProtection {
    private BlockProtection() {}

    static boolean canPlace(Level level, Player player, BlockPos pos, Map<BlockPos, BlockState> placements) {
        if (!level.mayInteract(player, pos)) return false;

        BlockState state = placements.get(pos);
        BlockState against = level.getBlockState(pos.below());
        if (ModUtil.isNCNLoaded()) {
            against = TurbinePlacement.attachment(pos, placements, against);
        }
        BlockSnapshot snapshot = BlockSnapshot.create(level.dimension(), level, pos);
        BlockEvent.EntityPlaceEvent event = new BlockEvent.EntityPlaceEvent(snapshot, against, player) {
            @Override
            public BlockState getPlacedBlock() {
                return state;
            }

            @Override
            public BlockState getState() {
                return state;
            }
        };
        return !post(event);
    }

    static boolean canBreak(Level level, Player player, BlockPos pos) {
        if (!level.mayInteract(player, pos)) return false;
        return !post(
                new BlockEvent.BreakEvent(level, pos, level.getBlockState(pos), player));
    }

    static boolean post(Event event) {
        return MinecraftForge.EVENT_BUS.post(event);
    }
}
