package igentuman.mbtool.item;

import igentuman.mbtool.Mbtool;
import igentuman.mbtool.util.MultiblocksProvider;
import igentuman.mbtool.config.MbtoolConfig;
import igentuman.mbtool.container.MultibuilderContainer;
import igentuman.mbtool.util.MultiblockStructure;
import igentuman.mbtool.network.SyncMultibuilderParamsPacket;
import igentuman.mbtool.network.SyncRuntimeStructurePacket;
import igentuman.mbtool.util.*;
import igentuman.mbtool.registration.MbtoolDataComponents;
import net.minecraft.core.HolderLookup;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.network.PacketDistributor;

import javax.annotation.Nonnull;
import java.util.List;
import java.util.UUID;

import static igentuman.mbtool.Mbtool.MBTOOL;
import static igentuman.mbtool.util.ModUtil.isGtLoaded;

public class MultibuilderItem extends Item {
    
    // Inventory configuration
    public static final int INVENTORY_SIZE = 40; // 40 slots
    private static final int STACK_SIZE = 512; // Standard stack size
    public int delay = 0;

    public MultibuilderItem(Properties pProperties) {
        super(pProperties);
    }
    
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack itemStack = player.getItemInHand(hand);
        int slot = hand == InteractionHand.MAIN_HAND ? player.getInventory().selected : 40; // 40 is offhand slot
        
        if(player.isSteppingCarefully()) {
            // Open GUI when sneaking - only on server side
            if (!level.isClientSide) {
                player.openMenu(new MenuProvider() {
                    @Override
                    public Component getDisplayName() {
                        return Component.translatable("gui.mbtool.multibuilder");
                    }

                    @Override
                    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
                        return new MultibuilderContainer(containerId, player.blockPosition(), playerInventory, slot);
                    }
                }, buf -> {
                    buf.writeBlockPos(player.blockPosition());
                    buf.writeInt(slot);
                });
            }
            return InteractionResultHolder.success(itemStack);
        } else {
            if(delay > 0) return InteractionResultHolder.pass(itemStack);
            delay = 40;
            // Build multiblock when not sneaking
            if (level.isClientSide) {
                int rotation = getRotation(itemStack);

                    MultiblockStructure runtimeStructure = getRuntimeStructure(itemStack);
                if(runtimeStructure != null) {
                    // Send runtimeStructure to server to build (with air blocks filtered out)
                    CompoundTag filteredNbt = MultiblockStructure.filterAirBlocks(runtimeStructure.getStructureNbt());
                    PacketDistributor.sendToServer(
                            new SyncRuntimeStructurePacket(filteredNbt, rotation, hand, igentuman.mbtool.client.BlockReplacementState.snapshot()));
                    if(itemStack.getOrDefault(MbtoolDataComponents.STRUCTURE_RECIPE.get(), -1) >= 0) {
                        setRuntimeStructure(itemStack, null);
                    }
                    return InteractionResultHolder.success(itemStack);
                }
                // Client side: validate and send packet to server
                if(hasRecipe(itemStack)) {
                    int recipeIndex = itemStack.getOrDefault(MbtoolDataComponents.STRUCTURE_RECIPE.get(), -1);
                    // Ensure structures are loaded on client
                    if (MultiblocksProvider.structures.isEmpty()) {
                        MultiblocksProvider.getStructures();
                    }
                    
                    // Validate recipe index on client
                    if (recipeIndex >= 0 && recipeIndex < MultiblocksProvider.structures.size()) {
                        // Send packet to server with current parameters
                        setRuntimeStructure(itemStack, null);
                        PacketDistributor.sendToServer(
                            new SyncMultibuilderParamsPacket(recipeIndex, rotation, hand, igentuman.mbtool.client.BlockReplacementState.snapshot()));
                        return InteractionResultHolder.success(itemStack);
                    } else {
                        player.sendSystemMessage(Component.translatable("message.mbtool.invalid_recipe"));
                        return InteractionResultHolder.fail(itemStack);
                    }
                } else {
                    player.sendSystemMessage(Component.translatable("message.mbtool.no_recipe"));
                    return InteractionResultHolder.fail(itemStack);
                }
            } else {
                // Server side: packet handling will take care of building
                // This should not be reached in normal operation since client sends packet
                return InteractionResultHolder.pass(itemStack);
            }
        }
    }
    
    @Override
    public boolean isRepairable(@Nonnull ItemStack stack) {
        return false;
    }

    @Override
    public boolean isBookEnchantable(ItemStack stack, ItemStack book) {
        return false;
    }

    public boolean canEquip(ItemStack stack, EquipmentSlot armorType, Entity entity) {
        return false;
    }

    @Override
    public int getBarColor(ItemStack pStack) {
        return Mth.hsvToRgb(Math.max(0.0F, getBarWidth(pStack)/(float)MAX_BAR_WIDTH)/3.0F, 1.0F, 1.0F);
    }

    protected int getEnergyMaxStorage() {
        return MbtoolConfig.getMaxEnergy();
    }
    
    protected int getEnergyTransferRate() {
        return MbtoolConfig.getEnergyTransferRate();
    }
    
    public static int getInventorySize() {
        return INVENTORY_SIZE;
    }

    public CustomEnergyStorage getEnergy(ItemStack stack) {
        return new CustomEnergyStorage(stack, getEnergyMaxStorage(), getEnergyTransferRate(), getEnergyTransferRate());
    }
    
    public IItemHandler getInventory(ItemStack stack) {
        return getInventory(stack, resolveRegistryAccess());
    }

    private static HolderLookup.Provider resolveRegistryAccess() {
        if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            if (mc.level != null) {
                return mc.level.registryAccess();
            }
        } else {
            net.minecraft.server.MinecraftServer server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
            if (server != null) {
                return server.registryAccess();
            }
        }
        return null;
    }

    public IItemHandler getInventory(ItemStack stack, HolderLookup.Provider provider) {
        return new ItemInventoryHandler(stack, getInventorySize(), provider);
    }
    
    public ItemInventoryHandler getInventoryHandler(ItemStack stack, HolderLookup.Provider provider) {
        IItemHandler handler = getInventory(stack, provider);
        if (handler instanceof ItemInventoryHandler) {
            return (ItemInventoryHandler) handler;
        }
        return null;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        CustomEnergyStorage energyStorage = getEnergy(stack);
        if (energyStorage == null) return 0;
        float chargeRatio = (float) energyStorage.getEnergyStored() / (float) getEnergyMaxStorage();
        return (int) Math.min(13, 13 * chargeRatio);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true; // Always show energy bar
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> list, TooltipFlag flag) {
        CustomEnergyStorage energyStorage = getEnergy(stack);
        if (energyStorage != null) {
            if(isGtLoaded()) {
               /* list.add(TextUtils.__("tooltip.mbtool.energy_stored",
                        GTUtils.formatEUEnergy(energyStorage.getEnergyStored()),
                        GTUtils.formatEUEnergy(getEnergyMaxStorage())).withStyle(ChatFormatting.BLUE));*/
            } else {
                list.add(TextUtils.__("tooltip.mbtool.energy_stored",
                        TextUtils.formatEnergy(energyStorage.getEnergyStored()),
                        TextUtils.formatEnergy(getEnergyMaxStorage())).withStyle(ChatFormatting.BLUE));
            }
        }
        
        // Show inventory information
        IItemHandler inventory = getInventory(stack, context.registries());
        if (inventory != null) {
            int usedSlots = 0;
            for (int i = 0; i < inventory.getSlots(); i++) {
                if (!inventory.getStackInSlot(i).isEmpty()) {
                    usedSlots++;
                }
            }
            list.add(Component.translatable("tooltip.mbtool.inventory_slots", usedSlots, getInventorySize())
                .withStyle(ChatFormatting.GRAY));
        }
    }
    
    /**
     * Check if the item has enough energy
     */
    public boolean hasEnergy(ItemStack stack, int amount) {
        CustomEnergyStorage energyStorage = getEnergy(stack);
        return energyStorage != null && energyStorage.getEnergyStored() >= amount;
    }
    
    /**
     * Consume energy from the item
     */
    public boolean consumeEnergy(ItemStack stack, int amount) {
        CustomEnergyStorage energyStorage = getEnergy(stack);
        if (energyStorage != null && energyStorage.getEnergyStored() >= amount) {
            energyStorage.extractEnergy(amount, false);
            return true;
        }
        return false;
    }
    
    /**
     * Add energy to the item
     */
    public int addEnergy(ItemStack stack, int amount) {
        CustomEnergyStorage energyStorage = getEnergy(stack);
        if (energyStorage != null) {
            return energyStorage.receiveEnergy(amount, false);
        }
        return 0;
    }
    
    /**
     * Get an item from the inventory
     */
    public ItemStack getInventoryItem(ItemStack multibuilderStack, int slot, HolderLookup.Provider provider) {
        IItemHandler inventory = getInventory(multibuilderStack, provider);
        if (inventory != null && slot >= 0 && slot < inventory.getSlots()) {
            return inventory.getStackInSlot(slot);
        }
        return ItemStack.EMPTY;
    }
    
    /**
     * Insert an item into the inventory
     */
    public ItemStack insertInventoryItem(ItemStack multibuilderStack, ItemStack itemToInsert, boolean simulate, HolderLookup.Provider provider) {
        IItemHandler inventory = getInventory(multibuilderStack, provider);
        if (inventory != null) {
            // Try to insert into any available slot
            for (int i = 0; i < inventory.getSlots(); i++) {
                itemToInsert = inventory.insertItem(i, itemToInsert, simulate);
                if (itemToInsert.isEmpty()) {
                    break;
                }
            }
        }
        return itemToInsert;
    }
    
    /**
     * Extract an item from the inventory
     */
    public ItemStack extractInventoryItem(ItemStack multibuilderStack, int slot, int amount, boolean simulate, HolderLookup.Provider provider) {
        IItemHandler inventory = getInventory(multibuilderStack, provider);
        if (inventory != null && slot >= 0 && slot < inventory.getSlots()) {
            return inventory.extractItem(slot, amount, simulate);
        }
        return ItemStack.EMPTY;
    }

    /**
     * 0 = no rotation, 1 = 90 degrees, 2 = 180 degrees, 3 = 270 degrees
     * @param stack
     * @return
     */
    public int getRotation(ItemStack stack) {
        return stack.getOrDefault(MbtoolDataComponents.STRUCTURE_ROTATION.get(), 0);
    }

    public void rotate(ItemStack stack, int dir) {
        int rotation = getRotation(stack);
        if(rotation + dir < 0) {
            rotation = 3;
        } else {
            rotation = (rotation + dir) % 4;
        }
        stack.set(MbtoolDataComponents.STRUCTURE_ROTATION.get(), rotation);
    }
    
    /**
     * Check if the item has a recipe stored
     */
    public boolean hasRecipe(ItemStack stack) {
        if (getRuntimeStructure(stack) != null) {
            return true;
        }
        
        Integer recipeIndex = stack.get(MbtoolDataComponents.STRUCTURE_RECIPE.get());
        if (recipeIndex == null) {
            return false;
        }
        
        // Ensure structures are loaded
        if (MultiblocksProvider.structures.isEmpty()) {
            MultiblocksProvider.getStructures();
        }
        
        return recipeIndex >= 0 && recipeIndex < MultiblocksProvider.structures.size();
    }
    
    /**
     * Get the selected multiblock structure from the item
     */
    public MultiblockStructure getSelectedStructure(ItemStack stack) {
        if (!hasRecipe(stack)) {
            return null;
        }

        Integer recipeIndex = stack.get(MbtoolDataComponents.STRUCTURE_RECIPE.get());
        if (recipeIndex == null) {
            return null;
        }

        // Ensure structures are loaded
        if (MultiblocksProvider.structures.isEmpty()) {
            MultiblocksProvider.getStructures();
        }

        if (recipeIndex >= 0 && recipeIndex < MultiblocksProvider.structures.size()) {
            return MultiblocksProvider.structures.get(recipeIndex);
        }
        return null;
    }
    
    /**
     * Get the build position based on player's look direction
     * Uses the same logic as PreviewRenderer#getRayTraceHit
     */
    private BlockPos getBuildPosition(Player player) {
        Level world = player.level();
        
        if (player == null || world == null) return null;
        
        // Perform raycast for 64 blocks
        Vec3 eyePos = player.getEyePosition(1.0f);
        Vec3 lookVec = player.getViewVector(1.0f);
        Vec3 endPos = eyePos.add(lookVec.scale(64.0));
        
        BlockHitResult rayTrace = world.clip(new net.minecraft.world.level.ClipContext(
            eyePos, endPos, 
            net.minecraft.world.level.ClipContext.Block.OUTLINE, 
            net.minecraft.world.level.ClipContext.Fluid.NONE, 
            player
        ));

        if (rayTrace.getType() != HitResult.Type.BLOCK) {
            return null;
        }

        ItemStack mainItem = player.getItemInHand(InteractionHand.MAIN_HAND);
        ItemStack offItem = player.getItemInHand(InteractionHand.OFF_HAND);

        boolean main = !mainItem.isEmpty() && mainItem.is(MBTOOL.get()) && hasRecipe(mainItem);
        boolean off = !offItem.isEmpty() && offItem.is(MBTOOL.get()) && hasRecipe(offItem);

        if (!main && !off) return null;

        BlockPos hit = rayTrace.getBlockPos();
        BlockState state = world.getBlockState(hit);

        // Get the selected structure
        ItemStack multibuilderStack = main ? mainItem : offItem;
        int recipeIndex = multibuilderStack.getOrDefault(MbtoolDataComponents.STRUCTURE_RECIPE.get(), -1);
        
        // Ensure structures are loaded
        if (MultiblocksProvider.structures.isEmpty()) {
            MultiblocksProvider.getStructures();
        }
        
        if (recipeIndex < 0 || recipeIndex >= MultiblocksProvider.structures.size()) {
            return null;
        }
        
        MultiblockStructure structure = MultiblocksProvider.structures.get(recipeIndex);
        if (structure == null) return null;
        
        // Get rotation from item (if supported in the future)
        int rotation = getRotation(multibuilderStack);

        // Calculate placement position based on hit side
        Direction hitSide = rayTrace.getDirection();
        int maxSize = Math.max(structure.getWidth(), structure.getDepth()) - 1;
        
        switch (hitSide) {
            case DOWN:
                hit = hit.offset(0, -structure.getHeight(), 0);
                break;
            case UP:
                if (!state.canBeReplaced()) {
                    hit = hit.offset(0, 1, 0);
                }
                break;
            case EAST:
                hit = hit.offset(maxSize, 0, 0);
                break;
            case WEST:
                hit = hit.offset(-maxSize, 0, 0);
                break;
            case NORTH:
                hit = hit.offset(0, 0, -maxSize);
                break;
            case SOUTH:
                hit = hit.offset(0, 0, maxSize);
                break;
        }
        
        // Center the structure
        if (rotation == 0 || rotation == 2) {
            hit = hit.offset(-structure.getWidth() / 2, 0, -structure.getDepth() / 2);
        } else {
            hit = hit.offset(-structure.getDepth() / 2, 0, -structure.getWidth() / 2);
        }

        return hit;
    }

    /**
     * Set the runtime structure in the ItemStack's NBT
     * Air blocks are automatically filtered out to reduce data size
     */
    public void setRuntimeStructure(ItemStack stack, MultiblockStructure structure) {
        if (structure != null) {
            stack.remove(MbtoolDataComponents.STRUCTURE_RECIPE.get());
            // Filter out air blocks before storing
            CompoundTag filteredNbt = MultiblockStructure.filterAirBlocks(structure.getStructureNbt());
            stack.set(MbtoolDataComponents.RUNTIME_STRUCTURE.get(), filteredNbt);
        } else {
            stack.remove(MbtoolDataComponents.RUNTIME_STRUCTURE.get());
        }
    }

    public void inventoryTick(ItemStack pStack, Level pLevel, Entity pEntity, int pSlotId, boolean pIsSelected) {
        if(delay > 0) {
            delay--;
        }
    }
    
    /**
     * Get the runtime structure from the ItemStack's NBT
     */
    public MultiblockStructure getRuntimeStructure(ItemStack stack) {
        CompoundTag structureNbt = stack.get(MbtoolDataComponents.RUNTIME_STRUCTURE.get());
        if (structureNbt != null) {
            return new MultiblockStructure(structureNbt);
        }
        return null;
    }

    public MultiblockStructure getCurrentStructure(ItemStack stack) {
        MultiblockStructure structure = getRuntimeStructure(stack);
        if(structure == null) {
            structure = getSelectedStructure(stack);
        }
        return  structure;
    }

    public int getSelectedStructureId(ItemStack multibuilderStack) {
        return multibuilderStack.getOrDefault(MbtoolDataComponents.STRUCTURE_RECIPE.get(), -1);
    }

    public UUID getUUID(ItemStack multibuilderStack) {
        UUID uuid = multibuilderStack.get(MbtoolDataComponents.UUID.get());
        if (uuid == null) {
            uuid = UUID.randomUUID();
            multibuilderStack.set(MbtoolDataComponents.UUID.get(), uuid);
        }
        return uuid;
    }

    /**
     * Syncs the inventory to the client player after building
     */
    public static void syncInventoryToClient(ServerPlayer player, ItemStack multibuilderStack, InteractionHand hand) {
        if (player != null && player.containerMenu instanceof MultibuilderContainer container) {
            // Force a full sync of the container
            player.initInventoryMenu();
        }
    }

    public boolean isMeAccessAllowed(ItemStack multibuilderStack) {
        return multibuilderStack.getOrDefault(MbtoolDataComponents.ME_ACCESS.get(), false);
    }

    public static boolean isMeAutocraftingEnabled(ItemStack stack) {
        return stack.getOrDefault(MbtoolDataComponents.ME_AUTOCRAFTING.get(), false);
    }

    public static void setMeAutocraftingEnabled(ItemStack stack, boolean enabled) {
        stack.set(MbtoolDataComponents.ME_AUTOCRAFTING.get(), enabled);
    }

    public static boolean isIgnoreCollisions(ItemStack stack) {
        return stack.getOrDefault(MbtoolDataComponents.IGNORE_COLLISIONS.get(), false);
    }

    public static void setIgnoreCollisions(ItemStack stack, boolean enabled) {
        stack.set(MbtoolDataComponents.IGNORE_COLLISIONS.get(), enabled);
    }
}
