package com.ashley.ceconomy.registry;

import com.ashley.ceconomy.main.CEconomyRef;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public class SoundEventRegistry {

    // Deferred Register for Sound Events
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS = DeferredRegister.create(Registries.SOUND_EVENT, CEconomyRef.MOD_ID);

    // Sound Events
    public static final Supplier<SoundEvent> COIN = registerSound("item.coin");
    public static final Supplier<SoundEvent> CHEAP_MONEY_BAG = registerSound("item.cheap_money_bag");
    public static final Supplier<SoundEvent> RICH_MONEY_BAG = registerSound("item.rich_money_bag");

    private static Supplier<SoundEvent> registerSound(String name) {
        return SOUND_EVENTS.register(name, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(CEconomyRef.MOD_ID, name)));
    }
}
