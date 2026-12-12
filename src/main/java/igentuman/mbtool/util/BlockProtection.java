package igentuman.mbtool.util;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.level.BlockEvent;

final class BlockProtection {
    private BlockProtection() {}

    static boolean canPlace(Level level, Player player, BlockPos pos, BlockState state) {
        if (!level.mayInteract(player, pos)) return false;

        BlockSnapshot snapshot = BlockSnapshot.create(level.dimension(), level, pos);
        BlockEvent.EntityPlaceEvent event = new BlockEvent.EntityPlaceEvent(
                snapshot, level.getBlockState(pos.below()), player) {
            @Override
            public BlockState getPlacedBlock() {
                return state;
            }

            @Override
            public BlockState getState() {
                return state;
            }
        };
        return !isCanceled(event);
    }

    static boolean canBreak(Level level, Player player, BlockPos pos) {
        if (!level.mayInteract(player, pos)) return false;
        return !isCanceled(new BlockEvent.BreakEvent(level, pos, level.getBlockState(pos), player));
    }

    private static <T extends BlockEvent & ICancellableEvent> boolean isCanceled(T event) {
        return NeoForge.EVENT_BUS.post(event).isCanceled();
    }
}
