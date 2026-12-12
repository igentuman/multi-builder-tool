package igentuman.mbtool.util;

import igentuman.mbtool.registration.MbtoolDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Manages placed structures stored in the multibuilder tool's NBT data
 */
public class PlacedStructuresManager {
    private static final String NBT_KEY = "placedStructures";
    
    /**
     * Add a placed structure to the multibuilder tool's Data Components
     */
    public static void addPlacedStructure(ItemStack multibuilderStack, String structureId, AABB boundingBox, UUID placedBy, int rotation) {
        addPlacedStructure(multibuilderStack, structureId, boundingBox, placedBy, rotation, java.util.Set.of());
    }

    public static void addPlacedStructure(ItemStack multibuilderStack, String structureId, AABB boundingBox, UUID placedBy,
                                          int rotation, java.util.Collection<BlockPos> sharedPositions) {
        if(structureId == null) return;
        CompoundTag existing = multibuilderStack.get(MbtoolDataComponents.PLACED_STRUCTURES.get());
        CompoundTag tag = existing == null ? new CompoundTag() : existing.copy();
        ListTag structuresList = tag.getList(NBT_KEY, Tag.TAG_COMPOUND);
        
        PlacedStructure structure = new PlacedStructure(structureId, boundingBox, placedBy, rotation, sharedPositions);
        structuresList.add(structure.toNBT());
        
        tag.put(NBT_KEY, structuresList);
        multibuilderStack.set(MbtoolDataComponents.PLACED_STRUCTURES.get(), tag);
    }
    
    /**
     * Get all placed structures from the multibuilder tool's Data Components
     */
    public static List<PlacedStructure> getPlacedStructures(ItemStack multibuilderStack) {
        List<PlacedStructure> structures = new ArrayList<>();
        CompoundTag tag = multibuilderStack.get(MbtoolDataComponents.PLACED_STRUCTURES.get());
        
        if (tag != null && tag.contains(NBT_KEY)) {
            ListTag structuresList = tag.getList(NBT_KEY, Tag.TAG_COMPOUND);
            for (int i = 0; i < structuresList.size(); i++) {
                CompoundTag structureTag = structuresList.getCompound(i);
                structures.add(new PlacedStructure(structureTag));
            }
        }
        
        return structures;
    }
    
    /**
     * Find a placed structure that contains the given position
     */
    public static PlacedStructure findStructureAt(ItemStack multibuilderStack, BlockPos pos) {
        List<PlacedStructure> structures = getPlacedStructures(multibuilderStack);
        PlacedStructure sharedMatch = null;
        
        for (PlacedStructure structure : structures) {
            if (structure.contains(pos)) {
                if (!structure.isShared(pos)) {
                    return structure;
                }
                if (sharedMatch == null) {
                    sharedMatch = structure;
                }
            }
        }
        
        return sharedMatch;
    }
    
    /**
     * Remove a placed structure from the multibuilder tool's Data Components
     */
    public static boolean removePlacedStructure(ItemStack multibuilderStack, PlacedStructure structureToRemove) {
        CompoundTag existing = multibuilderStack.get(MbtoolDataComponents.PLACED_STRUCTURES.get());
        
        if (existing == null || !existing.contains(NBT_KEY)) {
            return false;
        }
        CompoundTag tag = existing.copy();
        
        ListTag structuresList = tag.getList(NBT_KEY, Tag.TAG_COMPOUND);
        ListTag newStructuresList = new ListTag();
        boolean removed = false;
        
        for (int i = 0; i < structuresList.size(); i++) {
            CompoundTag structureTag = structuresList.getCompound(i);
            PlacedStructure structure = new PlacedStructure(structureTag);
            
            // Compare by bounding box and structure ID
            if (!structure.getBoundingBox().equals(structureToRemove.getBoundingBox()) ||
                !structure.getStructureId().equals(structureToRemove.getStructureId())) {
                newStructuresList.add(structureTag);
            } else {
                removed = true;
            }
        }
        
        tag.put(NBT_KEY, newStructuresList);
        multibuilderStack.set(MbtoolDataComponents.PLACED_STRUCTURES.get(), tag);
        return removed;
    }
    
    /**
     * Clear all placed structures from the multibuilder tool's Data Components
     */
    public static void clearPlacedStructures(ItemStack multibuilderStack) {
        multibuilderStack.remove(MbtoolDataComponents.PLACED_STRUCTURES.get());
    }
}