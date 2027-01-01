package com.absolutelynotxine.boh.registry;

import com.absolutelynotxine.boh.BeastsOfTheHorizon;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModParticles {
    public static final DeferredRegister<net.minecraft.core.particles.ParticleType<?>> PARTICLE_TYPES =
            DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, BeastsOfTheHorizon.MOD_ID);

    public static final RegistryObject<SimpleParticleType> STENONICHUS_ZZZ =
            PARTICLE_TYPES.register("stenonichus_zzz", () -> new SimpleParticleType(false));

    private ModParticles() {
    }
}