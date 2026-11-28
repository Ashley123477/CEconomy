package com.ashley.ceconomy.block;

import net.minecraft.core.BlockPos;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;


public class RaritaniumOreBlock extends DropExperienceBlock {

    public RaritaniumOreBlock(float hardness, SoundType soundType, MapColor mapColor) {
        // Specify the experience drop range using UniformInt
        super(UniformInt.of(3, 7), BlockBehaviour.Properties.of()
                .mapColor(mapColor)
                .strength(hardness)
                .requiresCorrectToolForDrops()
                .sound(soundType));
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())) {
            // Check if the level is client-side to play the sound
            if (!level.isClientSide) {
                // Play the amethyst block break sound at the block's position
                level.playSound(
                        null, // Null means all players will hear it
                        pos, // The position of the sound
                        net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_BREAK, // The sound event
                        net.minecraft.sounds.SoundSource.BLOCKS, // The sound category
                        1.0F, // Volume (1.0 is default)
                        1.0F // Pitch (1.0 is default)
                );
            }

            // Call the parent method to ensure standard behavior
            super.onRemove(state, level, pos, newState, isMoving);
        }
    }
}
