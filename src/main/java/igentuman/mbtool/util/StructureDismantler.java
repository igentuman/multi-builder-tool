package igentuman.mbtool.util;

import igentuman.mbtool.config.MbtoolConfig;
import igentuman.mbtool.item.MultibuilderItem;
import igentuman.mbtool.integration.DismantleCompatibility;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.items.IItemHandler;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.List;
import java.util.Map;

public class StructureDismantler {
    
    /**
     * Dismantles a placed structure and adds blocks to the multibuilder inventory
     */
    public static DismantleResult dismantleStructure(Level level, Player player, ItemStack multibuilderStack, PlacedStructure structure) {
        if (level.isClientSide) {
            return new DismantleResult(false, Component.literal("Cannot dismantle on client side"));
        }
        
        boolean isCreative = player.isCreative();
        
        // Get the original structure definition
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
            BlockPos pos = anchor.offset(rotateBlockPos(entry.getKey(), originalStructure, structure.getRotation()));
            if (!entry.getValue().isAir() && !structure.isShared(pos)) expected.put(pos, entry.getValue());
        }

        // Remove installed spawners before their heart. A failed removal leaves the heart
        // available to discover the remaining linked spawners on the next attempt.
        Map<BlockPos, BlockState> blocksToRemove = new LinkedHashMap<>();
        for (var entry : expected.entrySet()) {
            BlockPos pos = entry.getKey();
            BlockState current = level.getBlockState(pos);
            if (!current.isAir() && shouldDismantleBlock(entry.getValue(), current)) {
                for (BlockPos spawner : DismantleCompatibility.getAttachedSpawners(level, pos, current)) {
                    if (!structure.isShared(spawner)) blocksToRemove.put(spawner, level.getBlockState(spawner));
                }
            }
        }

        Set<BlockPos> affectedPositions = new LinkedHashSet<>(blocksToRemove.keySet());
        for (var entry : expected.entrySet()) {
            BlockPos pos = entry.getKey();
            BlockState current = level.getBlockState(pos);
            if (current.isAir()) continue;
            var part = DismantleCompatibility.getFormedPart(level, pos);
            BlockState material = part == null ? current : part.originalState();
            if (!shouldDismantleBlock(entry.getValue(), material)) continue;
            if (part != null) {
                // IE disassembly restores the entire machine, including positions outside
                // the clicked part. Never modify a shared block or a neighbouring machine.
                if (part.restoredBlocks().isEmpty()) return incompatibleMultiblock();
                for (var restored : part.restoredBlocks().entrySet()) {
                    BlockState owned = expected.get(restored.getKey());
                    if (structure.isShared(restored.getKey())
                            || (restored.getValue().isAir() ? !level.getBlockState(restored.getKey()).isAir()
                            : owned == null || !shouldDismantleBlock(owned, restored.getValue()))) {
                        return incompatibleMultiblock();
                    }
                }
                affectedPositions.addAll(part.restoredBlocks().keySet());
            }
            blocksToRemove.put(pos, entry.getValue());
            affectedPositions.add(pos);
        }

        if (blocksToRemove.isEmpty()) {
            return new DismantleResult(false, Component.translatable("message.mbtool.no_blocks_to_dismantle"));
        }
        for (BlockPos pos : affectedPositions) {
            if (!canPlayerBreakBlockAt(level, player, pos)) {
                return new DismantleResult(false, Component.translatable("message.mbtool.cannot_break_protected",
                        pos.getX(), pos.getY(), pos.getZ()));
            }
        }

        int totalEnergyCost = blocksToRemove.size() * MbtoolConfig.getEnergyPerBlock() / 2;
        IItemHandler inventory = null;
        if (!isCreative) {
            MultibuilderItem item = (MultibuilderItem) multibuilderStack.getItem();
            if (!item.hasEnergy(multibuilderStack, totalEnergyCost)) {
                return new DismantleResult(false, Component.translatable("message.mbtool.insufficient_energy",
                        TextUtils.formatEnergy(totalEnergyCost)));
            }
            inventory = getInventory(multibuilderStack);
            if (inventory == null) {
                return new DismantleResult(false, Component.translatable("message.mbtool.no_inventory"));
            }
            // Insert into a copy cumulatively: independent simulations reuse the same free slots.
            IItemHandler simulated = copyInventory(inventory);
            for (BlockPos pos : blocksToRemove.keySet()) {
                for (ItemStack drop : Block.getDrops(level.getBlockState(pos), (ServerLevel) level, pos, level.getBlockEntity(pos))) {
                    if (!insertItemIntoInventory(simulated, drop, false).isEmpty()) {
                        return new DismantleResult(false, Component.translatable("message.mbtool.insufficient_inventory_space"));
                    }
                }
            }
        }

        int blocksRemoved = 0;
        for (var entry : blocksToRemove.entrySet()) {
            BlockPos pos = entry.getKey();
            // Removing the first IE part restores the other ingredients. Read their new
            // states and block entities rather than using the formed-state drop snapshot.
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) continue;
            var part = DismantleCompatibility.getFormedPart(level, pos);
            if (!shouldDismantleBlock(entry.getValue(), part == null ? state : part.originalState())) continue;
            var blockEntity = level.getBlockEntity(pos);
            List<ItemStack> drops = part == null && !isCreative
                    ? Block.getDrops(state, (ServerLevel) level, pos, blockEntity) : List.of();
            if (!level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3) || !level.getBlockState(pos).isAir()) break;
            blocksRemoved++;
            if (!isCreative) {
                // IE records the master helper during onRemove/disassembly. Its loot table
                // needs that context to return machine contents exactly once.
                if (part != null) drops = Block.getDrops(state, (ServerLevel) level, pos, blockEntity);
                for (ItemStack drop : drops) {
                    ItemStack remaining = insertItemIntoInventory(inventory, drop, false);
                    // Disassembly can expose contents absent from preflight loot. Preserve overflow.
                    if (!remaining.isEmpty()) player.drop(remaining, false);
                }
            }
        }

        if (!isCreative && blocksRemoved > 0) {
            ((MultibuilderItem) multibuilderStack.getItem()).consumeEnergy(multibuilderStack,
                    blocksRemoved * MbtoolConfig.getEnergyPerBlock() / 2);
        }
        boolean complete = expected.keySet().stream().allMatch(pos -> level.getBlockState(pos).isAir())
                && blocksToRemove.keySet().stream().allMatch(pos -> level.getBlockState(pos).isAir());
        if (blocksRemoved > 0) {
            level.playSound(null, BlockPos.containing(boundingBox.getCenter()), SoundEvents.NETHERITE_BLOCK_BREAK,
                    net.minecraft.sounds.SoundSource.BLOCKS, 1.0f, 1.0f);
        }
        return new DismantleResult(blocksRemoved > 0, complete,
                Component.translatable(complete ? "message.mbtool.structure_dismantled"
                        : "message.mbtool.structure_partially_dismantled", blocksRemoved));
    }

    private static DismantleResult incompatibleMultiblock() {
        return new DismantleResult(false, Component.translatable("message.mbtool.multiblock_dismantle_outside_structure"));
    }

    private static IItemHandler copyInventory(IItemHandler inventory) {
        ItemInventoryHandler copy = new ItemInventoryHandler(inventory.getSlots(), 512) {
            @Override
            public int getSlotLimit(int slot) { return inventory.getSlotLimit(slot); }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) { return inventory.isItemValid(slot, stack); }
        };
        for (int slot = 0; slot < inventory.getSlots(); slot++) copy.setStackInSlot(slot, inventory.getStackInSlot(slot).copy());
        return copy;
    }

    /**
     * Checks if a player can break a block at the given position (respects claim systems)
     */
    private static boolean canPlayerBreakBlockAt(Level level, Player player, BlockPos pos) {
        return BlockProtection.canBreak(level, player, pos);
    }
    
    /**
     * Get inventory from multibuilder item
     */
    private static IItemHandler getInventory(ItemStack stack) {
        return (IItemHandler) CapabilityUtils.getPresentCapability(stack, 
            net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER);
    }
    
    /**
     * Insert an item into the inventory
     */
    private static ItemStack insertItemIntoInventory(IItemHandler inventory, ItemStack itemToInsert, boolean simulate) {
        ItemStack remaining = itemToInsert.copy();
        
        // Try to insert into any available slot
        for (int i = 0; i < inventory.getSlots() && !remaining.isEmpty(); i++) {
            remaining = inventory.insertItem(i, remaining, simulate);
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
    
    /**
     * Rotate a block position the same way MultiblockBuilder does at placement.
     */
    private static BlockPos rotateBlockPos(BlockPos relativePos, MultiblockStructure structure, int rotation) {
        if (rotation == 0) return relativePos;

        int xo = relativePos.getX() - structure.getMinX();
        int yo = relativePos.getY() - structure.getMinY();
        int zo = relativePos.getZ() - structure.getMinZ();

        int rotatedX = xo;
        int rotatedZ = zo;
        int bWidth = structure.getDepth();
        int bLength = structure.getWidth();

        switch (rotation) {
            case 1:
                rotatedZ = xo;
                rotatedX = (bWidth - zo - 1);
                break;
            case 2:
                rotatedX = (bLength - xo - 1);
                rotatedZ = (bWidth - zo - 1);
                break;
            case 3:
                rotatedZ = (bLength - xo - 1);
                rotatedX = zo;
                break;
        }

        return new BlockPos(rotatedX + structure.getMinX(), yo + structure.getMinY(), rotatedZ + structure.getMinZ());
    }
    
    /**
     * Ignore state properties, and accept configured equivalents or variants sharing an item.
     * Transformed blocks without an item need an explicit equivalency entry.
     */
    static boolean shouldDismantleBlock(BlockState originalState, BlockState currentState) {
        if (originalState.isAir() || currentState.isAir()) {
            return false;
        }

        Block originalBlock = originalState.getBlock();
        Block currentBlock = currentState.getBlock();
        if (originalBlock == currentBlock
                || DismantleCompatibility.areWootCells(originalState, currentState)
                || BlockEquivalencyManager.areBlocksEquivalent(originalBlock, currentBlock)) {
            return true;
        }

        // Itemless blocks all map to AIR; that does not make them equivalent.
        return originalBlock.asItem() != Items.AIR
                && originalBlock.asItem() == currentBlock.asItem();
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
            return success && complete;
        }

        public Component getMessage() {
            return message;
        }
    }
}
