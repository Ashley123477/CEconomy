package com.ashley.ceconomy.block;

import com.ashley.ceconomy.api.currency.network.ICurrencyNetwork;
import com.ashley.ceconomy.api.security.ISecuredBlock;
import com.ashley.ceconomy.api.security.SecurityProfile;
import com.ashley.ceconomy.block.entity.CurrencyNetworkCableBlockEntity;
import com.ashley.ceconomy.main.CEconomyMain;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class CurrencyNetworkCableBlock extends CurrencyNetworkCableFullBlock {

    public static final BooleanProperty UP = BooleanProperty.create("up");
    public static final BooleanProperty DOWN = BooleanProperty.create("down");
    public static final BooleanProperty NORTH = BooleanProperty.create("north");
    public static final BooleanProperty EAST = BooleanProperty.create("east");
    public static final BooleanProperty SOUTH = BooleanProperty.create("south");
    public static final BooleanProperty WEST = BooleanProperty.create("west");
    public static final BooleanProperty DOWNUP = BooleanProperty.create("downup");
    public static final BooleanProperty NORTHSOUTH = BooleanProperty.create("northsouth");
    public static final BooleanProperty EASTWEST = BooleanProperty.create("eastwest");

    private static final VoxelShape CORE_AABB = Block.box(5, 5, 5, 11, 11, 11);
    private static final VoxelShape DOWN_AABB = Block.box(6, 0, 6, 10, 10, 10);
    private static final VoxelShape UP_AABB = Block.box(6, 6, 6, 10, 16, 10);
    private static final VoxelShape NORTH_AABB = Block.box(6, 6, 0, 10, 10, 5);
    private static final VoxelShape EAST_AABB = Block.box(6, 6, 6, 16, 10, 10);
    private static final VoxelShape SOUTH_AABB = Block.box(6, 6, 6, 10, 10, 16);
    private static final VoxelShape WEST_AABB = Block.box(0, 6, 6, 10, 10, 10);
    private static final VoxelShape DOWNUP_AABB = Block.box(6, 0, 6, 10, 16, 10);
    private static final VoxelShape NORTHSOUTH_AABB = Block.box(6, 6, 0, 10, 10, 16);
    private static final VoxelShape EASTWEST_AABB = Block.box(0, 6, 6, 16, 10, 10);

    public CurrencyNetworkCableBlock(BlockBehaviour.Properties properties) {
        super(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.0F, 6.0F).noOcclusion());
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(UP, false)
                .setValue(DOWN, false)
                .setValue(NORTH, false)
                .setValue(EAST, false)
                .setValue(SOUTH, false)
                .setValue(WEST, false)
                .setValue(DOWNUP, false)
                .setValue(NORTHSOUTH, false)
                .setValue(EASTWEST, false));
    }

    private boolean canCableConnectTo(Level level, BlockPos pos, Direction facing) {
        BlockPos otherPos = pos.relative(facing);
        return canBeConnectedTo(level, otherPos, facing.getOpposite());
    }

    private boolean canBeConnectedTo(Level level, BlockPos pos, Direction facing) {
        if (level.getBlockEntity(pos) instanceof ICurrencyNetwork currencyNetwork) {
            for (Direction dir : currencyNetwork.getConnectedDirections()) {
                if (facing == dir) {
                    return true;
                }
            }
        }
        return false;
    }

    private BlockState getState(Level level, BlockPos pos) {
        boolean down = canCableConnectTo(level, pos, Direction.DOWN);
        boolean up = canCableConnectTo(level, pos, Direction.UP);
        boolean north = canCableConnectTo(level, pos, Direction.NORTH);
        boolean east = canCableConnectTo(level, pos, Direction.EAST);
        boolean south = canCableConnectTo(level, pos, Direction.SOUTH);
        boolean west = canCableConnectTo(level, pos, Direction.WEST);

        boolean downup = down && up && (!north && !east && !south && !west);
        boolean northsouth = north && south && (!down && !up && !east && !west);
        boolean eastwest = east && west && (!north && !south && !down && !up);

        if (downup || northsouth || eastwest) {
            down = false;
            up = false;
            north = false;
            east = false;
            south = false;
            west = false;
        }

        return this.defaultBlockState()
                .setValue(DOWN, down)
                .setValue(UP, up)
                .setValue(NORTH, north)
                .setValue(EAST, east)
                .setValue(SOUTH, south)
                .setValue(WEST, west)
                .setValue(DOWNUP, downup)
                .setValue(NORTHSOUTH, northsouth)
                .setValue(EASTWEST, eastwest);
    }

    private VoxelShape getCollision(BlockState state) {
        List<VoxelShape> collidingBoxes = new ArrayList<>();

        if (state.getValue(DOWN)) collidingBoxes.add(DOWN_AABB);
        if (state.getValue(UP)) collidingBoxes.add(UP_AABB);
        if (state.getValue(NORTH)) collidingBoxes.add(NORTH_AABB);
        if (state.getValue(EAST)) collidingBoxes.add(EAST_AABB);
        if (state.getValue(SOUTH)) collidingBoxes.add(SOUTH_AABB);
        if (state.getValue(WEST)) collidingBoxes.add(WEST_AABB);

        if (state.getValue(DOWNUP)) collidingBoxes.add(DOWNUP_AABB);
        if (state.getValue(NORTHSOUTH)) collidingBoxes.add(NORTHSOUTH_AABB);
        if (state.getValue(EASTWEST)) collidingBoxes.add(EASTWEST_AABB);

        if (!state.getValue(DOWNUP) && !state.getValue(NORTHSOUTH) && !state.getValue(EASTWEST)) {
            collidingBoxes.add(CORE_AABB);
        }

        return Shapes.or(Shapes.empty(), collidingBoxes.toArray(new VoxelShape[0]));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return getCollision(state);
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();

        if (player != null) {
            BlockEntity blockEntity = level.getBlockEntity(pos);

            if (blockEntity instanceof CurrencyNetworkCableBlockEntity cableEntity) {
                boolean inheritedProfile = false;

                for (Direction direction : Direction.values()) {
                    BlockPos neighborPos = pos.relative(direction);
                    BlockEntity neighborEntity = level.getBlockEntity(neighborPos);

                    if (neighborEntity instanceof ISecuredBlock securedBlock) {
                        SecurityProfile neighborProfile = securedBlock.getSecurityProfile();
                        UUID playerUUID = player.getUUID();

                        if (!neighborProfile.canAccess(playerUUID)) {
                            if (!level.isClientSide) {
                                player.displayClientMessage(
                                        Component.literal("You cannot place this block next to a secured network!"), true);
                            }
                            return null; // Deny placement
                        }

                        cableEntity.getSecurityProfile().setSecurityProfile(neighborProfile);
                        inheritedProfile = true;
                    }
                }

                if (!inheritedProfile) {
                    cableEntity.applySecurityProfile(player); // Use the applySecurityProfile method here
                }
            }
        }

        return super.getStateForPlacement(context);
    }


    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);

        if (!level.isClientSide && placer instanceof Player player) {
            if (level.getBlockEntity(pos) instanceof CurrencyNetworkCableBlockEntity cableEntity) {
                boolean inheritedProfile = false;

                for (Direction direction : Direction.values()) {
                    BlockPos neighborPos = pos.relative(direction);
                    BlockEntity neighborEntity = level.getBlockEntity(neighborPos);

                    if (neighborEntity instanceof ISecuredBlock securedBlock) {
                        SecurityProfile neighborProfile = securedBlock.getSecurityProfile();
                        cableEntity.getSecurityProfile().setSecurityProfile(neighborProfile);
                        if (CEconomyMain.isDebugMode()) {
                            System.out.println("[DEBUG] Inherited SecurityProfile from neighbor: " + neighborProfile.getOwnerName());
                        }
                        inheritedProfile = true;
                        break;
                    }
                }

                if (!inheritedProfile) {
                    cableEntity.applySecurityProfile(player);
                    if (CEconomyMain.isDebugMode()) {
                        System.out.println("[DEBUG] Assigned new SecurityProfile to player: " + player.getName().getString());
                    }
                }
            }

            // Force an update of the block's state
            BlockState newState = getState(level, pos);
            level.setBlock(pos, newState, 3);

            // Notify neighboring blocks to update their state
            for (Direction direction : Direction.values()) {
                BlockPos neighborPos = pos.relative(direction);
                level.updateNeighborsAt(neighborPos, this);
            }
        }
    }




    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (level instanceof Level levelWorld) {
            // Recalculate the block state based on connections
            BlockState newState = getState(levelWorld, pos);
            levelWorld.setBlock(pos, newState, 3); // Update the block state with flags
            return newState;
        }
        return state;
    }


    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(UP, DOWN, NORTH, SOUTH, EAST, WEST, DOWNUP, NORTHSOUTH, EASTWEST);
    }

    @Override
    public PushReaction getPistonPushReaction(BlockState state) {
        return PushReaction.NORMAL;
    }
}
