package com.ashley.ceconomy.api.security;

import com.ashley.ceconomy.main.CEconomyMain;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** Registry for optional security integrations. */
public final class ExternalSecurityRegistry {

    private static final Map<ResourceLocation, ExternalSecurityProvider> PROVIDERS = new LinkedHashMap<>();

    private ExternalSecurityRegistry() {
    }

    public static synchronized void register(ResourceLocation id, ExternalSecurityProvider provider) {
        if (PROVIDERS.putIfAbsent(id, provider) != null) {
            throw new IllegalStateException("A CEconomy security provider is already registered as " + id);
        }
    }

    public static SecurityDecision checkAccess(Player player, ISecuredBlock securedBlock, SecurityAction action) {
        BlockEntity blockEntity = asBlockEntity(securedBlock);
        if (blockEntity == null || blockEntity.getLevel() == null) {
            return SecurityDecision.PASS;
        }

        boolean allowed = false;
        for (Map.Entry<ResourceLocation, ExternalSecurityProvider> entry : snapshot().entrySet()) {
            try {
                SecurityDecision decision = entry.getValue().checkAccess(
                        player, blockEntity.getLevel(), blockEntity.getBlockPos(), securedBlock, action);
                if (decision == SecurityDecision.DENY) {
                    return SecurityDecision.DENY;
                }
                allowed |= decision == SecurityDecision.ALLOW;
            } catch (RuntimeException exception) {
                CEconomyMain.LOGGER.error("Security provider {} failed an access check", entry.getKey(), exception);
                // A broken region integration must not unlock protected blocks.
                return SecurityDecision.DENY;
            }
        }
        return allowed ? SecurityDecision.ALLOW : SecurityDecision.PASS;
    }

    public static Optional<SecurityDomain> getSecurityDomain(ISecuredBlock securedBlock) {
        BlockEntity blockEntity = asBlockEntity(securedBlock);
        if (blockEntity == null || blockEntity.getLevel() == null) {
            return Optional.empty();
        }

        Level level = blockEntity.getLevel();
        BlockPos pos = blockEntity.getBlockPos();
        for (Map.Entry<ResourceLocation, ExternalSecurityProvider> entry : snapshot().entrySet()) {
            try {
                Optional<String> domain = entry.getValue().getSecurityDomain(level, pos, securedBlock);
                if (domain.isPresent() && !domain.get().isBlank()) {
                    return Optional.of(new SecurityDomain(entry.getKey(), domain.get()));
                }
            } catch (RuntimeException exception) {
                CEconomyMain.LOGGER.error("Security provider {} failed a domain lookup", entry.getKey(), exception);
                // Fail closed: a unique domain matches nothing, so the block shares no network.
                return Optional.of(new SecurityDomain(entry.getKey(), "lookup-failed:" + java.util.UUID.randomUUID()));
            }
        }
        return Optional.empty();
    }

    private static synchronized Map<ResourceLocation, ExternalSecurityProvider> snapshot() {
        return Map.copyOf(PROVIDERS);
    }

    private static BlockEntity asBlockEntity(ISecuredBlock securedBlock) {
        return securedBlock instanceof BlockEntity blockEntity ? blockEntity : null;
    }

    public record SecurityDomain(ResourceLocation providerId, String value) {
    }
}
