package com.ashley.ceconomy.registry;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.bus.api.IEventBus;
import com.mojang.serialization.Codec;
import net.minecraft.network.codec.ByteBufCodecs;
import com.ashley.ceconomy.main.CEconomyRef;

import java.util.function.Supplier;

public class DataComponentRegistry {

    // Deferred register for Data Components
    public static final DeferredRegister<DataComponentType<?>> DATA_COMPONENTS =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, CEconomyRef.MOD_ID);

    // Currency DataComponentType registration
    public static final Supplier<DataComponentType<Long>> WALLET_CURRENCY = DATA_COMPONENTS.register(
            "wallet_currency",
            () -> new DataComponentType.Builder<Long>()
                    .persistent(Codec.LONG)
                    .networkSynchronized(ByteBufCodecs.VAR_LONG)
                    .build()
    );

    public static final Supplier<DataComponentType<Boolean>> WRITTEN_CHECK = DATA_COMPONENTS.register(
            "written_check",
            () -> new DataComponentType.Builder<Boolean>()
                    .persistent(Codec.BOOL)
                    .networkSynchronized(ByteBufCodecs.BOOL)
                    .build()
    );

    // Register the DeferredRegister with the mod event bus
    public static void registerComponents(IEventBus eventBus) {
        DATA_COMPONENTS.register(eventBus);
    }
}
