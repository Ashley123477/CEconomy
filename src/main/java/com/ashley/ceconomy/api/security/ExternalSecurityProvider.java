package com.ashley.ceconomy.api.security;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.Optional;

/**
 * Optional integration point for plot, claim, or permission mods.
 *
 * <p>CEconomy has no knowledge of those mods. An integration registers a
 * provider at runtime and evaluates its own rules for the supplied position.</p>
 */
public interface ExternalSecurityProvider {

    default SecurityDecision checkAccess(Player player, Level level, BlockPos pos,
                                         ISecuredBlock securedBlock, SecurityAction action) {
        return SecurityDecision.PASS;
    }

    /**
     * Returns a stable domain identifier for blocks which should be considered
     * part of the same secured network. For example, a rented plot can return
     * its resident-team identifier for every position inside that plot.
     */
    default Optional<String> getSecurityDomain(Level level, BlockPos pos, ISecuredBlock securedBlock) {
        return Optional.empty();
    }
}
