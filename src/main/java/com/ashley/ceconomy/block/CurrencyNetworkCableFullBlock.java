package com.ashley.ceconomy.block;

import com.ashley.ceconomy.api.security.ISecuredBlock;
import com.ashley.ceconomy.api.security.SecurityProfile;
import com.ashley.ceconomy.block.entity.CurrencyNetworkCableBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;

import javax.annotation.Nullable;
import java.util.UUID;

public class CurrencyNetworkCableFullBlock extends Block implements EntityBlock {

    public CurrencyNetworkCableFullBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    /**
     * Handles security checks and applies security profiles on placement.
     */
    protected boolean handleSecurityOnPlacement(Level level, BlockPos pos, Player player) {
        BlockEntity blockEntity = level.getBlockEntity(pos);

        if (blockEntity instanceof ISecuredBlock securedBlock) {
            boolean inheritedProfile = false;

            for (Direction direction : Direction.values()) {
                BlockPos neighborPos = pos.relative(direction);
                BlockEntity neighborEntity = level.getBlockEntity(neighborPos);

                if (neighborEntity instanceof ISecuredBlock neighborSecuredBlock) {
                    SecurityProfile neighborProfile = neighborSecuredBlock.getSecurityProfile();
                    UUID playerUUID = player.getUUID();

                    if (!neighborProfile.canAccess(playerUUID)) {
                        if (!level.isClientSide) {
                            player.displayClientMessage(Component.literal("You cannot place this block next to a secured network!"), true);
                        }
                        return false; // Deny placement
                    }

                    securedBlock.getSecurityProfile().setSecurityProfile(neighborProfile);
                    inheritedProfile = true;
                }
            }

            if (!inheritedProfile) {
                securedBlock.applySecurityProfile(player);
            }
        }

        return true; // Placement allowed
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        BlockPos pos = context.getClickedPos();

        if (player != null && !handleSecurityOnPlacement(level, pos, player)) {
            return null; // Deny placement
        }

        return super.getStateForPlacement(context);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);

        if (!level.isClientSide && placer instanceof Player player) {
            handleSecurityOnPlacement(level, pos, player);
        }
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CurrencyNetworkCableBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return null; // Add a ticker if needed
    }
}
