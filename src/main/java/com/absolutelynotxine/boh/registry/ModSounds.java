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

    public static final RegistryObject<SoundEvent> GRAN_ALCA_IDLE = register("mob.gran_alca.idle");
    public static final RegistryObject<SoundEvent> GRAN_ALCA_HURT = register("mob.gran_alca.hurt");
    public static final RegistryObject<SoundEvent> GRAN_ALCA_ATTACK = register("mob.gran_alca.attack");
    public static final RegistryObject<SoundEvent> GRAN_ALCA_ROAR = register("mob.gran_alca.roar");
    public static final RegistryObject<SoundEvent> GRAN_ALCA_DEATH = register("mob.gran_alca.death");

    private ModSounds() {
    }

    private static RegistryObject<SoundEvent> register(String name) {
        return SOUND_EVENTS.register(name, () -> SoundEvent.createVariableRangeEvent(
                ResourceLocation.fromNamespaceAndPath(BeastsOfTheHorizon.MOD_ID, name)
        ));
    }
}
