package com.absolutelynotxine.boh.registry;

import com.absolutelynotxine.boh.BeastsOfTheHorizon;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, BeastsOfTheHorizon.MOD_ID);

    public static final RegistryObject<SoundEvent> STENONICHUS_AMBIENT =
            register("stenonichus_ambient");
    public static final RegistryObject<SoundEvent> STENONICHUS_HURT =
            register("stenonichus_hurt");
    public static final RegistryObject<SoundEvent> STENONICHUS_DEATH =
            register("stenonichus_death");
    public static final RegistryObject<SoundEvent> STENONICHUS_ATTACK =
            register("stenonichus_attack");
    public static final RegistryObject<SoundEvent> STENONICHUS_ROAR =
            register("stenonichus_roar");
    public static final RegistryObject<SoundEvent> STENONICHUS_STEP =
            register("stenonichus_step");
    public static final RegistryObject<SoundEvent> SABERTOOTH_SALMON_ATTACK =
            register("sabertooth_salmon_attack");

    private ModSounds() {
    }

    private static RegistryObject<SoundEvent> register(String name) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(BeastsOfTheHorizon.MOD_ID, name);
        return SOUND_EVENTS.register(name, () -> SoundEvent.createVariableRangeEvent(id));
    }
}
