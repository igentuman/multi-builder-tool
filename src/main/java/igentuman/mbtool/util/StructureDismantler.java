package igentuman.mbtool.util;

import igentuman.mbtool.config.MbtoolConfig;
import igentuman.mbtool.integration.DismantleCompatibility;
import igentuman.mbtool.item.MultibuilderItem;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static igentuman.mbtool.util.MultiblockBuilder.rotateBlockPos;

public class StructureDismantler {
    
    /**
     * Dismantles a placed structure and adds blocks to the multibuilder inventory
     */
    public static DismantleResult dismantleStructure(Level level, Player player, ItemStack multibuilderStack, PlacedStructure structure) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return new DismantleResult(false, Component.literal("Cannot dismantle on client side"));
        }

        MultiblockStructure originalStructure = getOriginalStructure(structure.getStructureId());
        if (originalStructure == null) {
            return new DismantleResult(false, Component.translatable("message.mbtool.structure_not_found"));
        }

        AABB boundingBox = structure.getBoundingBox();
        BlockPos anchor = new BlockPos(
                (int) boundingBox.minX - originalStructure.getMinX(),
                (int) boundingBox.minY - originalStructure.getMinY(),
                (int) boundingBox.minZ - originalStructure.getMinZ());
        Map<BlockPos, BlockState> expected = new LinkedHashMap<>();
        for (var entry : originalStructure.getBlocks().entrySet()) {
            if (entry.getValue().isAir()) continue;
            BlockPos pos = anchor.offset(rotateBlockPos(entry.getKey(), originalStructure, structure.getRotation()));
            if (!structure.isShared(pos)) expected.put(pos, entry.getValue());
        }

        Map<BlockPos, BlockState> blocksToRemove = new LinkedHashMap<>();
        Map<BlockPos, BlockState> structureBlocks = new LinkedHashMap<>();
        Set<BlockPos> formedPositions = new LinkedHashSet<>();
        for (var entry : expected.entrySet()) {
            BlockPos pos = entry.getKey();
            BlockState current = level.getBlockState(pos);
            if (current.isAir()) continue;
            BlockState original = DismantleCompatibility.getFormedPartMaterial(level, pos);
            if (!shouldDismantleBlock(entry.getValue(), original == null ? current : original)) continue;

            if (original != null && !formedPositions.contains(pos)) {
                // Breaking one IE part restores the template at every position in the machine.
                Map<BlockPos, BlockState> restored = DismantleCompatibility.getRestoredBlocks(level, pos);
                if (restored.isEmpty()) return incompatibleMultiblock();
                for (var block : restored.entrySet()) {
                    BlockState owned = expected.get(block.getKey());
                    if (structure.isShared(block.getKey()) || (!block.getValue().isAir()
                            && (owned == null || !shouldDismantleBlock(owned, block.getValue())))) {
                        return incompatibleMultiblock();
                    }
                }
                formedPositions.addAll(restored.keySet());
            }
            for (BlockPos spawner : DismantleCompatibility.getAttachedSpawners(level, pos, current)) {
                if (!structure.isShared(spawner)) blocksToRemove.put(spawner, level.getBlockState(spawner));
            }
            structureBlocks.put(pos, entry.getValue());
        }

        // Keep each heart available for a retry until its attached spawners have been removed.
        structureBlocks.forEach(blocksToRemove::putIfAbsent);
        if (blocksToRemove.isEmpty()) {
            return new DismantleResult(false, Component.translatable("message.mbtool.no_blocks_to_dismantle"));
        }
        Set<BlockPos> affectedPositions = new LinkedHashSet<>(blocksToRemove.keySet());
        affectedPositions.addAll(formedPositions);
        for (BlockPos pos : affectedPositions) {
            if (!BlockProtection.canBreak(level, player, pos)) {
                return new DismantleResult(false, Component.translatable("message.mbtool.cannot_break_protected",
                        pos.getX(), pos.getY(), pos.getZ()));
            }
        }

        boolean creative = player.isCreative();
        int energyPerBlock = creative ? 0 : MbtoolConfig.getEnergyPerBlock();
        if (!(multibuilderStack.getItem() instanceof MultibuilderItem item)) {
            return new DismantleResult(false, Component.translatable("message.mbtool.no_inventory"));
        }
        IItemHandler inventory = null;
        if (!creative) {
            long totalEnergyCost = (long) blocksToRemove.size() * energyPerBlock / 2;
            if (totalEnergyCost > Integer.MAX_VALUE || !item.hasEnergy(multibuilderStack, (int) totalEnergyCost)) {
                return new DismantleResult(false, Component.translatable("message.mbtool.insufficient_energy",
                        TextUtils.formatEnergy(totalEnergyCost)));
            }

            inventory = item.getInventory(multibuilderStack, level.registryAccess());
            // Inserting into a detached handler reserves space for the entire batch.
            ItemInventoryHandler simulated = new ItemInventoryHandler(inventory.getSlots());
            for (int slot = 0; slot < inventory.getSlots(); slot++) {
                simulated.setStackInSlot(slot, inventory.getStackInSlot(slot).copy());
            }
            for (BlockPos pos : blocksToRemove.keySet()) {
                for (ItemStack drop : Block.getDrops(level.getBlockState(pos), serverLevel, pos, level.getBlockEntity(pos))) {
                    if (!insertDrop(simulated, drop).isEmpty()) {
                        return new DismantleResult(false, Component.translatable("message.mbtool.insufficient_inventory_space"));
                    }
                }
            }
        }

        int blocksRemoved = 0;
        for (var entry : blocksToRemove.entrySet()) {
            BlockPos pos = entry.getKey();
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) continue;
            BlockState original = DismantleCompatibility.getFormedPartMaterial(level, pos);
            if (original != null && !formedPositions.contains(pos)) break;
            if (!shouldDismantleBlock(entry.getValue(), original == null ? state : original)) break;

            var blockEntity = level.getBlockEntity(pos);
            List<ItemStack> drops = !creative && original == null
                    ? Block.getDrops(state, serverLevel, pos, blockEntity) : List.of();
            if (!level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL) || !level.getBlockState(pos).isAir()) {
                break;
            }
            blocksRemoved++;

            if (!creative) {
                // IE's removal callback retains the master context used to return the machine's contents.
                if (original != null) drops = Block.getDrops(state, serverLevel, pos, blockEntity);
                for (ItemStack drop : drops) {
                    ItemStack remaining = insertDrop(inventory, drop);
                    if (!remaining.isEmpty()) player.drop(remaining, false);
                }
            }
        }

        if (blocksRemoved > 0) {
            if (!creative) {
                item.consumeEnergy(multibuilderStack, (int) ((long) blocksRemoved * energyPerBlock / 2));
            }
            level.playSound(null, BlockPos.containing(boundingBox.getCenter()), SoundEvents.NETHERITE_BLOCK_BREAK,
                    SoundSource.BLOCKS, 1.0f, 1.0f);
        }
        boolean complete = expected.keySet().stream().allMatch(pos -> level.getBlockState(pos).isAir())
                && blocksToRemove.keySet().stream().allMatch(pos -> level.getBlockState(pos).isAir());
        return new DismantleResult(blocksRemoved > 0, complete,
                Component.translatable(complete ? "message.mbtool.structure_dismantled"
                        : "message.mbtool.structure_partially_dismantled", blocksRemoved));
    }

    private static DismantleResult incompatibleMultiblock() {
        return new DismantleResult(false, Component.translatable("message.mbtool.multiblock_dismantle_outside_structure"));
    }

    private static ItemStack insertDrop(IItemHandler inventory, ItemStack drop) {
        ItemStack remaining = drop;
        for (int slot = 0; slot < inventory.getSlots() && !remaining.isEmpty(); slot++) {
            remaining = inventory.insertItem(slot, remaining, false);
        }
        return remaining;
    }

    /**
     * Get the original structure definition by ID
     */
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
                || DismantleCompatibility.areWootCells(original, current)
                || BlockEquivalencyManager.areBlocksEquivalent(original, current);
    }

    /**
     * Result of a dismantle operation
     */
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
