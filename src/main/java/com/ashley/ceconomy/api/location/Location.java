package com.ashley.ceconomy.api.location;


import com.ashley.ceconomy.api.sound.SoundHelper;
import net.minecraft.client.resources.model.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.util.Collections;
import java.util.List;

/**
 * Generic object used to store a location in a Level.
 * Contains helpful Block methods.
 */
public class Location {

    private Level level;
    private BlockPos blockPos;

    /**
     * @param level The Level of the Location.
     * @param x     The x position of the Location.
     * @param y     The y position of the Location.
     * @param z     The z position of the Location.
     */
    public Location(Level level, int x, int y, int z) {
        this.level = level;
        this.blockPos = new BlockPos(x, y, z);
    }

    /**
     * @param world    The Level of the Location.
     * @param blockPos The Block Position of the Location.
     */
    public Location(Level world, BlockPos blockPos) {
        this.level = world;
        this.blockPos = blockPos;
    }

    /**
     * Creates a Location from a Block Entity.
     * @param blockEntity The Block Entity to get the Location from.
     */
    public Location(BlockEntity blockEntity) {
        this(blockEntity.getLevel(), blockEntity.getBlockPos().getX(), blockEntity.getBlockPos().getY(), blockEntity.getBlockPos().getZ());
    }

    /**
     * Creates a Location from an Entity.
     * @param entity The Entity to get the Location from.
     */
    public Location(Entity entity) {
        this(entity.level(), entity.getBlockX(), entity.getBlockY(), entity.getBlockZ());
    }

    /**
     * @return A new Location with the same values.
     */
    public Location copy() {
        return new Location(this.level, this.blockPos);
    }

    /**
     * @return The Level this Location is in.
     */
    public Level getLevel() {
        return level;
    }

    /**
     * Sets the Level this Location is in.
     * @param world The new Level.
     */
    public void setLevel(Level world) {
        this.level = world;
    }

    /**
     * @return The Block Position of this Location.
     */
    public BlockPos getBlockPos() {
        return this.blockPos;
    }

    /**
     * Sets the Block Position this Location is in.
     * @param blockPos The new Block Position.
     */
    public void setBlockPos(BlockPos blockPos) {
        this.blockPos = blockPos;
    }

    /**
     * @return The x position of this Location.
     */
    public int getX() {
        return blockPos.getX();
    }

    /**
     * @return The y position of this Location.
     */
    public int getY() {
        return blockPos.getY();
    }

    /**
     * @return The z position of this Location.
     */
    public int getZ() {
        return blockPos.getZ();
    }

    /**
     * @return A centered Vector at this Location.
     */
    public Vec3 getVector() {
        return new Vec3(getX() + 0.5D, getY() + 0.5D, getZ() + 0.5D);
    }

    /**
     * Offsets this Location by coordinates.
     * @param x The x amount to move.
     * @param y The y amount to move.
     * @param z The z amount to move.
     */
    public void offset(int x, int y, int z) {
        setBlockPos(blockPos.offset(x, y, z));
    }


    /**
     * Offsets this Location in a direction.
     * @param dir      The direction to move.
     * @param distance The distance to move.
     */
    public void relative(Direction dir, int distance) {
        setBlockPos(blockPos.relative(dir, distance));
    }

    /**
     * Offsets this Location in a direction.
     * @param dir The direction to move.
     */
    public void relative(Direction dir) {
        setBlockPos(blockPos.relative(dir));
    }

    /**
     * @return The Block at this Location.
     */
    public Block getBlock() {
        return getBlockState().getBlock();
    }

    /**
     * @return The current light value at this Location.
     */
    public int getLightValue() {
        return level.getBrightness(LightLayer.BLOCK, getBlockPos());
    }

    /**
     * @param player    The Player who is breaking the Block.
     * @param heldStack The Item Stack being held by the Player.
     * @return The Block's drops at this Location.
     */
    public List<ItemStack> getBlockDropsFromBreaking(Player player, ItemStack heldStack) {
        BlockState state = getBlockState();
        BlockPos pos = getBlockPos();
        BlockEntity blockEntity = getBlockEntity();
        Level level = this.level;

        if (!(level instanceof ServerLevel)) {
            return Collections.emptyList();
        }
        ServerLevel serverWorld = (ServerLevel) level;

        // Create the LootParams.Builder with just the ServerLevel
        LootParams.Builder lootParamsBuilder = new LootParams.Builder(serverWorld)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                .withParameter(LootContextParams.BLOCK_STATE, state)
                .withParameter(LootContextParams.TOOL, heldStack)
                .withOptionalParameter(LootContextParams.BLOCK_ENTITY, blockEntity)
                .withOptionalParameter(LootContextParams.THIS_ENTITY, player);

        // Pass the builder directly to getDrops.
        return state.getDrops(lootParamsBuilder);
    }





    /**
     * @return The BlockState at this Location.
     */
    public BlockState getBlockState() {
        return level.getBlockState(blockPos);
    }

    /**
     * @return The BlockEntity at this Location.
     */
    public BlockEntity getBlockEntity() {
        return level.getBlockEntity(getBlockPos());
    }

    /**
     * @param location Reference Location.
     * @return The distance (in Blocks) between this Location and another.
     */
    public double getDistance(Location location) {

        int dx = getX() - location.getX();
        int dy = getY() - location.getY();
        int dz = getZ() - location.getZ();

        return Math.sqrt((dx * dx) + (dy * dy) + (dz * dz));
    }

    /**
     * Sets the Block at this location.
     * @param state The new BlockState.
     */
    public void setBlockWithUpdate(BlockState state) {
        level.setBlockAndUpdate(getBlockPos(), state);
    }

    /**
     * Sets the Block at this location.
     * @param state  The new BlockState.
     * @param placer The Player who created this change.
     */
    public void setBlockWithUpdate(BlockState state, Player placer) {
        setBlockWithUpdate(state);
        state.getBlock().setPlacedBy(level, getBlockPos(), state, placer, new ItemStack(state.getBlock()));
    }


    /**
     * Sets the Block at this location.
     * @param block The new Block.
     */
    public void setBlockWithUpdate(Block block) {
        setBlockWithUpdate(block.defaultBlockState());
    }

    /**
     * Sets the Block at this location.
     * @param block   The new Block.
     * @param context The context.
     */
    public void setBlockWithUpdate(Block block, BlockPlaceContext context) {
        setBlockWithUpdate(block.getStateForPlacement(context));
    }



    /**
     * Sets the Block at this location to Air.
     */
    public void setBlockToAir() {
        setBlockWithUpdate(Blocks.AIR);
    }

    /**
     * Breaks the Block at this location.
     * @param breaker The Player who broke the block.
     */
    public void breakBlock(Player breaker) {
        SoundHelper.playBlockBreak(this, getBlockState());

        if (breaker instanceof ServerPlayer serverPlayer) {
            serverPlayer.gameMode.destroyBlock(getBlockPos());
        }
    }


    /**
     * @return true if this Location is at 0, 0, 0.
     */
    public boolean isZero() {
        return getX() == 0 && getY() == 0 && getZ() == 0;
    }

    /**
     * @return true if the Block at this Location is Air.
     */
    public boolean isAirBlock() {
        return getBlock() == Blocks.AIR;
    }

    /**
     * @return true if a Block could be placed at this Location.
     */
    public boolean isBlockValidForPlacing() {
        BlockState state = getBlockState();
        if (state.isAir()) {
            return true;
        }

        // Construct a dummy placement context for checking replaceability.
        // Note: In a real scenario, you should provide a proper UseOnContext.
        BlockPos pos = getBlockPos();
        Vec3 hitVec = Vec3.atCenterOf(pos);
        BlockHitResult hitResult = new BlockHitResult(hitVec, Direction.UP, pos, false);

        // Passing null for the player can be problematic; if possible, supply an actual player.
        UseOnContext useOnContext = new UseOnContext((ServerLevel) level, null, InteractionHand.MAIN_HAND, ItemStack.EMPTY, hitResult);
        BlockPlaceContext placeContext = new BlockPlaceContext(useOnContext);

        return state.canBeReplaced(placeContext);
    }


    /**
     * @return true if the Block at this Location is a full cube.
     */
    public boolean isFullCube() {
        return getBlockState().isCollisionShapeFullBlock(level, getBlockPos());
    }


    /**
     * @param entity The Entity to check for.
     * @return true if the Entity exists at this Location
     */
    public boolean isEntityAtLocation(Entity entity) {

        int entityX = entity.getBlockX();
        int entityY = entity.getBlockY();
        int entityZ = entity.getBlockZ();

        return entityX == getX() && entityZ == getZ() && (entityY == getY() || entityY + 1 == getY());
    }

    /**
     * @return true if the Block at this Location has collision.
     */
    public boolean doesBlockHaveCollision() {
        return !getBlockState().getCollisionShape(level, getBlockPos(), CollisionContext.empty()).isEmpty();
    }


    /**
     * @param level The Level to construct the Location.
     * @param nbt   The tag that stored the Location.
     * @return A location constructed from an NBT Tag.
     */
    public static Location readFromNBT(Level level, CompoundTag nbt) {
        // Checks if the tag is missing a crucial value (integer type is 3).
        if (!nbt.contains("locX", 3) || !nbt.contains("locY", 3) || !nbt.contains("locZ", 3)) {
            return null;
        }

        int x = nbt.getInt("locX");
        int y = nbt.getInt("locY");
        int z = nbt.getInt("locZ");

        return new Location(level, x, y, z);
    }


    /**
     * Stores the Location in an NBT Tag.
     * @param nbt The tag to store the Location.
     */
    public void writeToNBT(CompoundTag nbt) {
        nbt.putInt("locX", getX());
        nbt.putInt("locY", getY());
        nbt.putInt("locZ", getZ());
    }

    @Override
    public boolean equals(Object obj) {

        if (obj instanceof Location newLoc) {
            return level.equals(newLoc.level) && getBlockPos().equals(newLoc.getBlockPos());
        }

        return super.equals(obj);
    }

    @Override
    public String toString() {
        return "[" + getX() + ", " + getY() + ", " + getZ() + "]";
    }
}