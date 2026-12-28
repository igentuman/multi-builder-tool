package igentuman.mbtool.util;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

final class BlockProtection {
    private BlockProtection() {}

    static boolean canPlace(Level level, Player player, BlockPos pos, BlockState state) {
        if (!level.mayInteract(player, pos)) return false;

        BlockSnapshot snapshot = BlockSnapshot.create(level.dimension(), level, pos);
        // Claim handlers need the planned state while the original block is still in the world.
        var event = new BlockEvent.EntityPlaceEvent(snapshot, level.getBlockState(pos.below()), player) {
            @Override
            public BlockState getPlacedBlock() {
                return state;
            }

            @Override
            public BlockState getState() {
                return state;
            }
        };
        return !NeoForge.EVENT_BUS.post(event).isCanceled();
    }

    static boolean canBreak(Level level, Player player, BlockPos pos) {
        return level.mayInteract(player, pos)
                && !NeoForge.EVENT_BUS.post(new BreakBlockEvent(level, pos, level.getBlockState(pos), player)).isCanceled();
    }
}
