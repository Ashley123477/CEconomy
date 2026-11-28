package com.ashley.ceconomy.block;

import com.ashley.ceconomy.api.currency.CurrencyHelper;
import com.ashley.ceconomy.api.currency.inventory.ICurrencyInventoryItem;
import com.ashley.ceconomy.api.security.SecurityAction;
import com.ashley.ceconomy.api.security.SecurityHelper;
import com.ashley.ceconomy.block.entity.BankBlockEntity;
import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.registry.BlockEntityTypeRegistry;
import com.ashley.ceconomy.screen.handler.BankScreenHandler;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;

import javax.annotation.Nullable;
import java.util.List;

public class BankBlock extends BaseEntityBlock {

    public BankBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BankBlock> codec() {
        return simpleCodec(BankBlock::new);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (CEconomyMain.isDebugMode()) {
            System.out.println("BankBlock: Player " + player.getName().getString() + " interacted with block at " + pos);
        }

        // Only run this on the server side
        if (!level.isClientSide) {
            BlockEntity blockEntity = level.getBlockEntity(pos);

            if (blockEntity instanceof BankBlockEntity bankBlockEntity) {
                // Check if the player has permission to access the bank
                if (SecurityHelper.canAccess(player, bankBlockEntity, SecurityAction.USE)) {
                    // Ensure we are dealing with a ServerPlayer to open the GUI
                    if (player instanceof ServerPlayer serverPlayer) {
                        openBankGUI(serverPlayer, bankBlockEntity, pos, state);
                        return InteractionResult.CONSUME; // Use CONSUME to avoid duplicate client handling
                    }
                } else {
                    player.displayClientMessage(Component.translatable("error.ceconomy.security.cant_access"), true);
                    return InteractionResult.FAIL;
                }
            }
        }

        return InteractionResult.SUCCESS; // Let the client handle visual feedback like animations
    }






    private void openBankGUI(ServerPlayer player, BankBlockEntity bankBlockEntity, BlockPos pos, BlockState state) {
        player.openMenu(new MenuProvider() {
            @Override
            public Component getDisplayName() {
                return state.getBlock().getName();
            }

            @Override
            public AbstractContainerMenu createMenu(int id, Inventory playerInventory, Player playerEntity) {
                // Wrap the level and position in ContainerLevelAccess
                ContainerLevelAccess access = ContainerLevelAccess.create(player.level(), pos);
                return new BankScreenHandler(id, playerInventory, bankBlockEntity, access);
            }
        }, buffer -> buffer.writeBlockPos(pos));

        // The balance is no longer in the block's client update tag; send it to the opener.
        com.ashley.ceconomy.packet.BankSyncPacket.sendToPlayer(player, bankBlockEntity);
        bankBlockEntity.notifyInventoryChanged();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);

        if (!level.isClientSide) {
            BlockEntity blockEntity = level.getBlockEntity(pos);

            if (blockEntity instanceof BankBlockEntity bankBlockEntity) {
                if (placer instanceof Player player) {
                    bankBlockEntity.applySecurityProfile(player); // Apply security profile
                    bankBlockEntity.setChanged(); // Mark the block entity as changed

                    if (CEconomyMain.isDebugMode()) {
                        System.out.println("BankBlock placed by: " + player.getName().getString());
                    }
                }

                // Transfer any additional NBT data from the stack to the block entity
                if (stack.has(DataComponents.CUSTOM_DATA)) {
                    CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
                    if (customData != null) {
                        CompoundTag nbt = customData.copyTag();
                        if (nbt != null) {
                            bankBlockEntity.loadAdditional(nbt, level.registryAccess());
                            bankBlockEntity.setChanged();
                        }
                    }
                }

                // In creative mode the placed item is not consumed, so restoring the item's
                // currency component would let a creative player place the same bank item
                // repeatedly and mint a new bank with the same balance each time. Skip the
                // restore for creative players; survival and non-player placement keep it.
                boolean isCreativePlacer = placer instanceof Player creativePlacer && creativePlacer.isCreative();
                if (!isCreativePlacer && stack.getItem() instanceof ICurrencyInventoryItem currencyItem) {
                    long itemCurrency = currencyItem.getCurrencyInventory(stack).getCurrency();
                    if (itemCurrency > 0) {
                        bankBlockEntity.getCurrencyInventory().depositCurrency(itemCurrency);
                        bankBlockEntity.setChanged();
                    }
                }
            }
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())) {
            BlockEntity blockEntity = level.getBlockEntity(pos);

            if (blockEntity instanceof BankBlockEntity bankBlockEntity) {
                for (int slot = 0; slot < bankBlockEntity.inventory.getSlots(); slot++) {
                    ItemStack stack = bankBlockEntity.inventory.getStackInSlot(slot);
                    if (!stack.isEmpty()) {
                        Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack);
                    }
                }
            }

            super.onRemove(state, level, pos, newState, isMoving);
        }
    }

    @Override
    protected void onExplosionHit(BlockState state, Level level, BlockPos pos,
                                  net.minecraft.world.level.Explosion explosion,
                                  java.util.function.BiConsumer<ItemStack, BlockPos> dropConsumer) {
        // Keep both the bank and its balance intact during every explosion.
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder builder) {
        if (CEconomyMain.isDebugMode()) {
            System.out.println("getDrops called for BankBlock at " + builder.getOptionalParameter(LootContextParams.ORIGIN));
        }

        BlockEntity blockEntity = builder.getOptionalParameter(LootContextParams.BLOCK_ENTITY);

        // If no block entity exists, return the default drops
        if (!(blockEntity instanceof BankBlockEntity bankBlockEntity)) {
            return super.getDrops(state, builder);
        }

        // Retrieve default drops from Minecraft's loot system
        List<ItemStack> defaultDrops = super.getDrops(state, builder);

        // Add custom NBT data to the first default drop (if applicable)
        if (!defaultDrops.isEmpty()) {
            ItemStack firstDrop = defaultDrops.get(0);
            CompoundTag nbt = new CompoundTag();
            CurrencyHelper.writeToNBT(nbt, bankBlockEntity.getCurrencyInventory().getCurrency());
            firstDrop.set(DataComponents.CUSTOM_DATA, CustomData.of(nbt));

        }

        if (CEconomyMain.isDebugMode()) {
            System.out.println("Custom drop logic applied for BankBlockEntity at " + bankBlockEntity.getBlockPos());
        }

        // Return the modified drops
        return defaultDrops;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BankBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
        return level.isClientSide ? null : createTickerHelper(blockEntityType, BlockEntityTypeRegistry.BANK.get(), BankBlockEntity::tick);
    }

    //Security
    // The BankBlock itself is not an ISecuredBlock; security is handled entirely by
    // the BankBlockEntity. The block previously implemented ISecuredBlock with a
    // null-returning profile, which was an NPE landmine for SecurityHelper calls.

    /**
     * Withers and the ender dragon break blocks without a player, which would skip the
     * ownership and "bank must be empty" checks on breaking. Mobs may never destroy this block.
     */
    @Override
    public boolean canEntityDestroy(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos,
                                    net.minecraft.world.entity.Entity entity) {
        return false;
    }
}
