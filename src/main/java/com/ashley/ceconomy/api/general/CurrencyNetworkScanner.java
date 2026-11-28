package com.ashley.ceconomy.api.general;

import com.ashley.ceconomy.api.currency.network.ICurrencyNetwork;
import com.ashley.ceconomy.api.location.Location;
import com.ashley.ceconomy.api.security.ISecuredBlock;
import com.ashley.ceconomy.api.security.SecurityHelper;
import com.ashley.ceconomy.config.CEconomyConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Performs a bounded breadth-first traversal across compatible currency
 * network block entities. Different network blocks intentionally have
 * different block states, so traversal must be based on ICurrencyNetwork
 * rather than equality with the origin Trading Post state.
 */
public final class CurrencyNetworkScanner {

    private final Location origin;
    private final ISecuredBlock originSecuredBlock;
    private final int maxScanSize;
    private final List<Location> collectedLocations = new ArrayList<>();

    /**
     * The BlockState argument is retained for source compatibility with the
     * old scanner. Network membership is determined by block entities.
     */
    public CurrencyNetworkScanner(Location origin, BlockState ignoredOriginState) {
        this.origin = origin.copy();
        BlockEntity originEntity = origin.getBlockEntity();
        this.originSecuredBlock = originEntity instanceof ISecuredBlock securedBlock ? securedBlock : null;
        this.maxScanSize = CEconomyConfig.COMMON.maxCurrencyNetworkSize.get();
    }

    public void scan(Location start, boolean ignoredRadiusScan) {
        collectedLocations.clear();

        ArrayDeque<Location> pending = new ArrayDeque<>();
        Set<BlockPos> visited = new HashSet<>();
        pending.add(start.copy());

        while (!pending.isEmpty() && collectedLocations.size() < maxScanSize) {
            Location current = pending.removeFirst();
            if (!visited.add(current.getBlockPos())) {
                continue;
            }

            BlockEntity currentEntity = current.getBlockEntity();
            if (!(currentEntity instanceof ICurrencyNetwork currentNetwork)
                    || !canShareNetwork(currentEntity)) {
                continue;
            }

            collectedLocations.add(current);

            for (Direction direction : currentNetwork.getConnectedDirections()) {
                Location next = current.copy();
                next.relative(direction);

                if (visited.contains(next.getBlockPos())) {
                    continue;
                }

                BlockEntity nextEntity = next.getBlockEntity();
                if (nextEntity instanceof ICurrencyNetwork nextNetwork
                        && connectsInDirection(nextNetwork, direction.getOpposite())) {
                    pending.addLast(next);
                }
            }
        }
    }

    public List<Location> getCollectedLocations() {
        return List.copyOf(collectedLocations);
    }

    private boolean canShareNetwork(BlockEntity candidate) {
        if (candidate == origin.getBlockEntity()) {
            return true;
        }
        if (originSecuredBlock == null) {
            return false;
        }
        if (candidate instanceof ISecuredBlock securedBlock) {
            return SecurityHelper.canShareNetwork(originSecuredBlock, securedBlock);
        }
        return true;
    }

    private static boolean connectsInDirection(ICurrencyNetwork network, Direction requiredDirection) {
        for (Direction direction : network.getConnectedDirections()) {
            if (direction == requiredDirection) {
                return true;
            }
        }
        return false;
    }
}
