package com.ashley.ceconomy.api.general;

import net.minecraft.client.Minecraft;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

public class NBTUtils {

    /**
     * Retrieves the appropriate HolderLookup.Provider for NBT serialization/deserialization.
     * @param level The current Level instance.
     * @return HolderLookup.Provider for registry access.
     */
    public static HolderLookup.Provider getHolderLookupProvider(Level level) {
        if (level instanceof ServerLevel serverLevel) {
            // Server-side: Use ServerLevel's registry access
            return serverLevel.registryAccess();
        } else if (Minecraft.getInstance().getConnection() != null) {
            // Client-side: Use the client registry access
            return Minecraft.getInstance().getConnection().registryAccess();
        } else {
            // Fallback if level or connection is not available
            throw new IllegalStateException("HolderLookup.Provider could not be determined!");
        }
    }
}
