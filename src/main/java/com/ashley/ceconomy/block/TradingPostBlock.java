package com.ashley.ceconomy.block;

import com.ashley.ceconomy.api.general.TradeHelper;
import com.ashley.ceconomy.api.security.SecurityHelper;
import com.ashley.ceconomy.api.security.SecurityAction;
import com.ashley.ceconomy.block.entity.TradingPostBlockEntity;
import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.registry.BlockEntityTypeRegistry;
import com.ashley.ceconomy.screen.handler.BulkTradeScreenHandler;
import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public class TradingPostBlock extends BaseEntityBlock {

    private static final VoxelShape SHAPE = Block.box(0.01F, 0.01F, 0.01F, 15.99F, 5, 15.99F);

    public TradingPostBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (CEconomyMain.isDebugMode()) {
            System.out.println("[DEBUG] use method called by player: " + player.getName().getString());
        }

        // Plot/team permissions are authoritative server data. Let the client send the
        // interaction and make the access/trade decision only on the server.
        if (level.isClientSide) {
            // A plain click trades at the terms this client is showing; the server refuses the
            // trade if the post changed in the meantime.
            if (!player.isCrouching() && level.getBlockEntity(pos) instanceof TradingPostBlockEntity post
                    && post.getMatchBinding() == null && post.isTradeValid()) {
                com.ashley.ceconomy.packet.TradingPostBulkTradePacket.sendClick(post);
            }
            return InteractionResult.SUCCESS;
        }

        if (level.getBlockEntity(pos) instanceof TradingPostBlockEntity tradingPost) {
            if (!SecurityHelper.canAccess(player, tradingPost, SecurityAction.USE)) {
                player.displayClientMessage(Component.translatable("error.ceconomy.security.cant_access")
                        .withStyle(ChatFormatting.RED), true);
                return InteractionResult.FAIL;
            }
            if (CEconomyMain.isDebugMode()) {
                System.out.println("[DEBUG] TradingPostBlockEntity found at position: " + pos);
            }
            if (player.isCrouching() || tradingPost.getMatchBinding() != null) {
                if (SecurityHelper.canAccess(player, tradingPost, SecurityAction.USE)) {
                    if (CEconomyMain.isDebugMode()) {
                        System.out.println("[DEBUG] Player is the owner. Opening bulk trade screen.");
                    }
                    openBulkTradeScreen(player, pos, tradingPost);
                } else {
                    if (CEconomyMain.isDebugMode()) {
                        System.out.println("[DEBUG] Player is not the owner. Denying access to bulk trade screen.");
                    }
                    if (!level.isClientSide) {
                        player.displayClientMessage(
                                Component.translatable("error.ceconomy.security.cant_access").withStyle(ChatFormatting.RED),
                                true
                        );
                    }
                    return InteractionResult.FAIL;
                }
            } else {
                if (CEconomyMain.isDebugMode()) {
                    System.out.println("[DEBUG] Player is trading.");
                }
                // The trade itself arrives as a packet carrying the terms the client saw.
            }
        }

        return InteractionResult.SUCCESS;
    }



    private void openBulkTradeScreen(Player player, BlockPos pos, TradingPostBlockEntity tradingPost) {
        if (player instanceof ServerPlayer serverPlayer) {

            boolean canAccessEdit = SecurityHelper.canAccess(player, tradingPost, SecurityAction.CONFIGURE);

            // Use openMenu instead of NetworkHooks.openScreen
            serverPlayer.openMenu(new MenuProvider() {
                @Override
                public Component getDisplayName() {
                    return Component.literal("Bulk Trade");
                }

                @Nullable
                @Override
                public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
                    return new BulkTradeScreenHandler(id, inventory, tradingPost, canAccessEdit);
                }
            }, buf -> {
                buf.writeBlockPos(pos);         // Write Block Position to buffer
                buf.writeBoolean(canAccessEdit); // Write access rights to buffer
            });
        }
    }


    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);

        if (placer instanceof Player player) {
            if (level.getBlockEntity(pos) instanceof TradingPostBlockEntity tradingPost) {
                tradingPost.setOwner(player.getUUID()); // Set the owner UUID
                tradingPost.applySecurityProfile(player);

                if (player.isCreative() && !player.isCrouching()) {
                    tradingPost.setAdminMode(true);
                    if (!level.isClientSide) {
                        player.displayClientMessage(
                                Component.literal("Admin Mode Enabled").withStyle(ChatFormatting.YELLOW),
                                true
                        );
                    }
                }
            }
        }
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TradingPostBlockEntity(pos, state);
    }

    @Override
    protected void onExplosionHit(BlockState state, Level level, BlockPos pos,
                                  net.minecraft.world.level.Explosion explosion,
                                  java.util.function.BiConsumer<ItemStack, BlockPos> dropConsumer) {
        // Explosions must not remove the post or release its stock.
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock()) && !level.isClientSide && !isMoving
                && level.getBlockEntity(pos) instanceof TradingPostBlockEntity post) {
            // Empty each slot before spawning it: repeated removal callbacks cannot duplicate stock.
            for (int slot = 0; slot < post.getInventory().getSlots(); slot++) {
                ItemStack stock = post.getInventory().extractItem(slot, Integer.MAX_VALUE, false);
                if (!stock.isEmpty()) Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stock);
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
        if (!state.is(newState.getBlock()) && level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            com.ashley.ceconomy.trades.TradeDirectory.get(serverLevel.getServer()).remove(serverLevel, pos);
        }
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, BlockEntityTypeRegistry.TRADING_POST.get(), TradingPostBlockEntity::tick);
    }

    @Override
    protected MapCodec<? extends TradingPostBlock> codec() {
        return simpleCodec(TradingPostBlock::new);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter blockGetter, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof TradingPostBlockEntity tradingPost) {
            return AbstractContainerMenu.getRedstoneSignalFromContainer((Container) tradingPost);
        }
        return 0;
    }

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
