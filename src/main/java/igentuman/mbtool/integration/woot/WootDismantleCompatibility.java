package igentuman.mbtool.integration.woot;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.registries.ForgeRegistries;
import wootrevived.woot.blocks.fake_spawner.FakeSpawnerBlockEntity;
import wootrevived.woot.multiblock.patterns.Patterns;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

public final class WootDismantleCompatibility {
    private WootDismantleCompatibility() {}

    public static Set<BlockPos> getAttachedSpawners(Level level, BlockPos heart, BlockState state) {
        var id = ForgeRegistries.BLOCKS.getKey(state.getBlock());
        if (id == null || !id.toString().equals("woot_revived:heart")
                || !state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) return Set.of();
        var positions = Patterns.getFakeSpawnersBlocks(state.getValue(BlockStateProperties.HORIZONTAL_FACING))
                .stream().map(block -> block.getLevelBlockPos(heart)).toList();
        return findAttachedSpawners(level, heart, positions);
    }

    static Set<BlockPos> findAttachedSpawners(Level level, BlockPos heart, Collection<BlockPos> positions) {
        Set<BlockPos> result = new LinkedHashSet<>();
        for (BlockPos pos : positions) {
            if (level.getBlockEntity(pos) instanceof FakeSpawnerBlockEntity spawner && spawner.isSameHeartPos(heart)) {
                result.add(pos.immutable());
            }
        }
        return result;
    }
}
