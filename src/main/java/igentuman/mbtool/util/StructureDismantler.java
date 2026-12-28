package igentuman.mbtool.util;

import igentuman.mbtool.config.MbtoolConfig;
import igentuman.mbtool.item.MultibuilderItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static igentuman.mbtool.util.MultiblockBuilder.rotateBlockPos;

public class StructureDismantler {
    private static final Set<String> WOOT_CELLS = Set.of(
            "copper_cell", "iron_cell", "gold_cell", "diamond_cell", "netherite_cell");

    public static DismantleResult dismantleStructure(Level level, Player player, ItemStack multibuilderStack,
                                                     PlacedStructure structure) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return failure(Component.literal("Cannot dismantle on client side"));
        }
        MultiblockStructure originalStructure = getOriginalStructure(structure.getStructureId());
        if (originalStructure == null) {
            return failure(Component.translatable("message.mbtool.structure_not_found"));
        }
        if (!(multibuilderStack.getItem() instanceof MultibuilderItem item)) {
            return failure(Component.translatable("message.mbtool.no_inventory"));
        }

        var boundingBox = structure.getBoundingBox();
        BlockPos anchor = new BlockPos(
                (int) boundingBox.minX - originalStructure.getMinX(),
                (int) boundingBox.minY - originalStructure.getMinY(),
                (int) boundingBox.minZ - originalStructure.getMinZ());
        Map<BlockPos, BlockState> expected = new LinkedHashMap<>();
        Map<BlockPos, BlockState> blocksToRemove = new LinkedHashMap<>();
        for (var entry : originalStructure.getBlocks().entrySet()) {
            if (entry.getValue().isAir()) continue;
            BlockPos pos = anchor.offset(rotateBlockPos(entry.getKey(), originalStructure, structure.getRotation()));
            if (structure.isShared(pos)) continue;

            expected.put(pos, entry.getValue());
            BlockState current = level.getBlockState(pos);
            if (shouldDismantleBlock(entry.getValue(), current)) {
                blocksToRemove.put(pos, current);
            }
        }

        if (blocksToRemove.isEmpty()) {
            return failure(Component.translatable("message.mbtool.no_blocks_to_dismantle"));
        }
        for (BlockPos pos : blocksToRemove.keySet()) {
            if (!BlockProtection.canBreak(level, player, pos)) {
                return failure(Component.translatable("message.mbtool.cannot_break_protected",
                        pos.getX(), pos.getY(), pos.getZ()));
            }
        }

        boolean creative = player.isCreative();
        int energyPerBlock = creative ? 0 : MbtoolConfig.getEnergyPerBlock();
        IItemHandler inventory = null;
        Map<BlockPos, List<ItemStack>> dropsByPosition = new LinkedHashMap<>();
        if (!creative) {
            long totalEnergyCost = (long) blocksToRemove.size() * energyPerBlock / 2;
            if (totalEnergyCost > Integer.MAX_VALUE || !item.hasEnergy(multibuilderStack, (int) totalEnergyCost)) {
                return failure(Component.translatable("message.mbtool.insufficient_energy",
                        TextUtils.formatEnergy(totalEnergyCost)));
            }

            inventory = item.getInventory(multibuilderStack, level.registryAccess());
            // Reserve space for the whole batch in a detached inventory.
            ItemInventoryHandler simulated = new ItemInventoryHandler(inventory.getSlots());
            for (int slot = 0; slot < inventory.getSlots(); slot++) {
                simulated.setStackInSlot(slot, inventory.getStackInSlot(slot).copy());
            }
            for (var entry : blocksToRemove.entrySet()) {
                BlockPos pos = entry.getKey();
                List<ItemStack> drops = Block.getDrops(entry.getValue(), serverLevel, pos, level.getBlockEntity(pos));
                for (ItemStack drop : drops) {
                    if (!insertDrop(simulated, drop.copy()).isEmpty()) {
                        return failure(Component.translatable("message.mbtool.insufficient_inventory_space"));
                    }
                }
                dropsByPosition.put(pos, drops);
            }
        }

        int blocksRemoved = 0;
        for (var entry : blocksToRemove.entrySet()) {
            BlockPos pos = entry.getKey();
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) continue;
            if (!shouldDismantleBlock(expected.get(pos), state)) break;

            List<ItemStack> drops = creative ? List.of() : dropsByPosition.get(pos);
            if (!creative && state != entry.getValue()) {
                // Neighbor updates can change the state and its drops during the batch.
                drops = Block.getDrops(state, serverLevel, pos, level.getBlockEntity(pos));
            }
            if (!level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL) || !level.getBlockState(pos).isAir()) {
                break;
            }
            blocksRemoved++;
            for (ItemStack drop : drops) {
                ItemStack remaining = insertDrop(inventory, drop);
                if (!remaining.isEmpty()) player.drop(remaining, false);
            }
        }

        if (blocksRemoved > 0) {
            if (!creative) {
                item.consumeEnergy(multibuilderStack, (int) ((long) blocksRemoved * energyPerBlock / 2));
            }
            level.playSound(null, BlockPos.containing(boundingBox.getCenter()), SoundEvents.NETHERITE_BLOCK_BREAK,
                    SoundSource.BLOCKS, 1.0f, 1.0f);
        }
        boolean complete = expected.keySet().stream().allMatch(pos -> level.getBlockState(pos).isAir());
        return new DismantleResult(blocksRemoved > 0, complete,
                Component.translatable(complete ? "message.mbtool.structure_dismantled"
                        : "message.mbtool.structure_partially_dismantled", blocksRemoved));
    }

    private static DismantleResult failure(Component message) {
        return new DismantleResult(false, false, message);
    }

    private static ItemStack insertDrop(IItemHandler inventory, ItemStack drop) {
        ItemStack remaining = drop;
        for (int slot = 0; slot < inventory.getSlots() && !remaining.isEmpty(); slot++) {
            remaining = inventory.insertItem(slot, remaining, false);
        }
        return remaining;
    }

    private static MultiblockStructure getOriginalStructure(String structureId) {
        for (MultiblockStructure structure : MultiblocksProvider.getStructures()) {
            if (structure.getName().equals(structureId)) {
                return structure;
            }
        }
        return null;
    }

    static boolean shouldDismantleBlock(BlockState originalState, BlockState currentState) {
        if (originalState.isAir() || currentState.isAir()) return false;
        Block original = originalState.getBlock();
        Block current = currentState.getBlock();
        return original == current
                || (original.asItem() != Items.AIR && original.asItem() == current.asItem())
                || BlockEquivalencyManager.areBlocksEquivalent(original, current)
                || (isWootCell(original) && isWootCell(current));
    }

    private static boolean isWootCell(Block block) {
        var id = BuiltInRegistries.BLOCK.getKey(block);
        return id.getNamespace().equals("woot_revived") && WOOT_CELLS.contains(id.getPath());
    }

    public static class DismantleResult {
        private final boolean success;
        private final boolean complete;
        private final Component message;

        public DismantleResult(boolean success, Component message) {
            this(success, success, message);
        }

        public DismantleResult(boolean success, boolean complete, Component message) {
            this.success = success;
            this.complete = complete;
            this.message = message;
        }

        public boolean isSuccess() {
            return success;
        }

        public boolean isComplete() {
            return complete;
        }

        public Component getMessage() {
            return message;
        }
    }
}
