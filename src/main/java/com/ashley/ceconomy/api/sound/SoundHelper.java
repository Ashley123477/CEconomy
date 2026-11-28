package com.ashley.ceconomy.api.sound;


import com.ashley.ceconomy.api.location.Location;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Use this class to play sounds. */
public class SoundHelper {

    /** Plays a global sound that everyone in the Level can hear. */
    public static void playGlobal(Level level, SoundProfile profile) {

        for (Player player : level.players()) {
            playAtLocationLocal(new Location(player), profile);
        }
    }

    /** Plays a sound at a Location. */
    public static void playAtLocation(Location location, SoundProfile profile) {
        location.getLevel().playSound(null, location.getBlockPos(), profile.getSoundEvent(), profile.getSoundCategory(), profile.getVolume(), profile.getPitch());
    }

    /** Plays a sound at a Location on client-side. */
    public static void playAtLocationLocal(Location location, SoundProfile profile) {
        location.getLevel().playSound(
                null,
                location.getX(),
                location.getY(),
                location.getZ(),
                profile.getSoundEvent(),
                profile.getSoundCategory(),
                profile.getVolume(),
                profile.getPitch()
        );
    }


    /** Plays a sound at a Player. */
    public static void playAtPlayer(Player player, SoundProfile profile) {
        player.level().playSound(null, new BlockPos(player.getBlockX(), player.getBlockY(), player.getBlockZ()), profile.getSoundEvent(), profile.getSoundCategory(), profile.getVolume(), profile.getPitch());
    }

    /** Players a Block's placing sound at a Location. */
    public static void playBlockPlace(Location location, BlockState state) {

        SoundProfile profile = new SoundProfile(state.getSoundType().getPlaceSound());
        profile.setCategory(SoundSource.BLOCKS);
        profile.setVolume(1);
        profile.setPitch(1);

        playAtLocation(location, profile);
    }

    /** Players a Block's break sound at a Location. */
    public static void playBlockBreak(Location location, BlockState state) {

        SoundProfile profile = new SoundProfile(state.getSoundType().getBreakSound());
        profile.setCategory(SoundSource.BLOCKS);
        profile.setVolume(1);
        profile.setPitch(1);

        playAtLocation(location, profile);
    }
}