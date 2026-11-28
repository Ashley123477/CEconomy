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

        // Disabling local security never overrides external region decisions.
        if (!com.ashley.ceconomy.config.CEconomyConfig.COMMON.securitySystem.get()) return true;
        if (player.isCreative()) {
            return true;
        }
        if (securedBlock instanceof com.ashley.ceconomy.block.entity.BankBlockEntity
                || securedBlock instanceof com.ashley.ceconomy.block.entity.TradingPostBlockEntity) {
            if (profile.getOwnerID() == null) return true;
            // Tenant roles are supplied by an external provider. Local fallback
            // allows members to use, but only the owner to administer these blocks.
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

        // Networks merge only between blocks of the same owner (or teammates when that is enabled);
        // allies may use each other's blocks but must not pool currency networks. Ownerless blocks keep
        // the profile's own rules (CPlots relies on them linking to the plot's bank).
        return origin.getSecurityProfile().canAccessWithoutAllies(candidate.getSecurityProfile().getOwnerID());
    }

}
