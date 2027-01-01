package com.absolutelynotxine.boh.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

public final class StenonichusZzzParticle extends TextureSheetParticle {
    private final SpriteSet sprites;
    private final float baseSize;

    private StenonichusZzzParticle(
            ClientLevel level,
            double x,
            double y,
            double z,
            double xSpeed,
            double ySpeed,
            double zSpeed,
            SpriteSet sprites
    ) {
        super(level, x, y, z, xSpeed, ySpeed, zSpeed);
        this.sprites = sprites;
        this.xd = xSpeed;
        this.yd = ySpeed;
        this.zd = zSpeed;
        this.lifetime = 36 + this.random.nextInt(13);
        this.baseSize = 0.07F + (float) Math.pow(this.random.nextFloat(), 3.0D) * 0.15F;
        this.quadSize = this.baseSize * 0.5F;
        this.gravity = 0.0F;
        this.friction = 0.99F;
        this.hasPhysics = false;
        this.alpha = 0.0F;
        this.setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        this.setSpriteFromAge(this.sprites);

        float ageRatio = this.age / (float) this.lifetime;
        if (ageRatio < 0.1F) {
            this.alpha = ageRatio / 0.1F;
        } else if (ageRatio < 0.7F) {
            this.alpha = Mth.lerp((ageRatio - 0.1F) / 0.6F, 1.0F, 0.9F);
        } else {
            this.alpha = 0.9F * (1.0F - (ageRatio - 0.7F) / 0.3F);
        }

        double ageSeconds = this.age / 20.0D;
        this.quadSize = this.baseSize * (float) Math.min(0.5D + ageSeconds, 1.2D);
        this.xd += Math.cos(Math.toRadians(ageSeconds * 200.0D)) * (0.35D / 400.0D);
        this.yd += 0.02D / 400.0D;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public static final class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(
                SimpleParticleType type,
                ClientLevel level,
                double x,
                double y,
                double z,
                double xSpeed,
                double ySpeed,
                double zSpeed
        ) {
            double horizontalX = (level.random.nextDouble() * 0.6D - 0.25D) * 0.02D;
            double horizontalZ = (level.random.nextDouble() * 0.5D - 0.25D) * 0.02D;
            return new StenonichusZzzParticle(
                    level,
                    x,
                    y,
                    z,
                    horizontalX + xSpeed,
                    0.02D + ySpeed,
                    horizontalZ + zSpeed,
                    this.sprites
            );
        }
    }
}