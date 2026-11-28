package com.ashley.ceconomy.api.security;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.Optional;

/** Optional integration point for plot, claim, or permission mods. */
public interface ExternalSecurityProvider {

    default SecurityDecision checkAccess(Player player, Level level, BlockPos pos,
                                         ISecuredBlock securedBlock, SecurityAction action) {
        return SecurityDecision.PASS;
    }

    default Optional<String> getSecurityDomain(Level level, BlockPos pos, ISecuredBlock securedBlock) {
        return Optional.empty();
    }
}
