package com.ashley.ceconomy.api.security;

import net.minecraft.world.entity.player.Player;

public class SecurityHelper {

    public static boolean canAccess(Player player, ISecuredBlock securedBlock) {
        return canAccess(player, securedBlock, SecurityAction.USE);
    }

    public static boolean canAccess(Player player, ISecuredBlock securedBlock, SecurityAction action) {
        SecurityProfile profile = securedBlock.getSecurityProfile();
        SecurityDecision externalDecision = ExternalSecurityRegistry.checkAccess(player, securedBlock, action);
        if (externalDecision != SecurityDecision.PASS) {
            return externalDecision == SecurityDecision.ALLOW;
        }

        if (!com.ashley.ceconomy.config.CEconomyConfig.COMMON.securitySystem.get()) return true;
        if (player.isCreative()) {
            return true;
        }
        if (securedBlock instanceof com.ashley.ceconomy.block.entity.BankBlockEntity
                || securedBlock instanceof com.ashley.ceconomy.block.entity.TradingPostBlockEntity) {
            if (profile.getOwnerID() == null) return true;
            // Tenant roles are supplied by an external provider
            return action == SecurityAction.USE
                    ? profile.canAccessWithoutAllies(player.getUUID())
                    : profile.getOwnerID().equals(player.getUUID());
        }
        return profile.getOwnerID() == null || profile.canAccess(player.getUUID());
    }

    public static boolean canShareNetwork(ISecuredBlock origin, ISecuredBlock candidate) {
        var originDomain = ExternalSecurityRegistry.getSecurityDomain(origin);
        var candidateDomain = ExternalSecurityRegistry.getSecurityDomain(candidate);

        if (originDomain.isPresent() || candidateDomain.isPresent()) {
            return originDomain.isPresent() && originDomain.equals(candidateDomain);
        }

        // Networks merge only between blocks of the same owner
        return origin.getSecurityProfile().canAccessWithoutAllies(candidate.getSecurityProfile().getOwnerID());
    }

}
