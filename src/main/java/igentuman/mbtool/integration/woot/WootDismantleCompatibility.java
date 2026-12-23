package igentuman.mbtool.integration.woot;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import wootrevived.woot.blocks.fake_spawner.FakeSpawnerBlockEntity;
import wootrevived.woot.blocks.heart.HeartBlock;
import wootrevived.woot.multiblock.patterns.Patterns;

import java.util.LinkedHashSet;
import java.util.Set;

public final class WootDismantleCompatibility {
    private WootDismantleCompatibility() {}

    public static Set<BlockPos> getAttachedSpawners(Level level, BlockPos heart, BlockState state) {
        if (!(state.getBlock() instanceof HeartBlock)) return Set.of();

        Set<BlockPos> result = new LinkedHashSet<>();
        for (var pattern : Patterns.getFakeSpawnersBlocks(state.getValue(BlockStateProperties.HORIZONTAL_FACING))) {
            BlockPos pos = pattern.getLevelBlockPos(heart);
            if (level.getBlockEntity(pos) instanceof FakeSpawnerBlockEntity spawner && spawner.isSameHeartPos(heart)) {
                result.add(pos.immutable());
            }
        }
        return result;
    }
}
