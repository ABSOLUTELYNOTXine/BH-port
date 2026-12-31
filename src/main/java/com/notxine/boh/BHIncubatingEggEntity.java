package com.notxine.boh;

import com.notxine.boh.generated.BHGeneratedCatalog;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

public final class BHIncubatingEggEntity extends BHCreatureEntity {
    private int incubationTicks;

    public BHIncubatingEggEntity(EntityType<? extends BHCreatureEntity> type, Level level) {
        super(type, level);
        setNoAi(true);
        setInvulnerable(false);
    }

    @Override
    protected void registerGoals() {
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        return InteractionResult.PASS;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || isRemoved()) {
            return;
        }
        BHGeneratedCatalog.EntitySpec spec = getSpec();
        if (!spec.incubatingEgg()) {
            return;
        }

        if (spec.hatchTicks() > 0) {
            incubationTicks++;
            if (spec.hatchStages() > 0 && incubationTicks % 20 == 0) {
                int stage = Math.min(spec.hatchStages() - 1,
                        (incubationTicks * spec.hatchStages()) / spec.hatchTicks());
                if (stage > getVariant()) {
                    setVariant(stage);
                }
            }
            if (incubationTicks >= spec.hatchTicks()) {
                hatch(spec);
            }
            return;
        }

        if (spec.hatchStages() > 0 && tickCount % 20 == 0) {
            boolean moss = level().getBlockState(blockPosition().below()).is(Blocks.MOSS_BLOCK);
            int chance = moss ? spec.hatchChanceOnMoss() : spec.hatchChance();
            if (chance > 0 && random.nextInt(80) < chance) {
                int stage = getVariant() + 1;
                if (stage >= spec.hatchStages()) {
                    hatch(spec);
                } else {
                    setVariant(stage);
                    level().playSound(null, blockPosition(), SoundEvents.TURTLE_EGG_CRACK,
                            SoundSource.NEUTRAL, 0.7F, 0.9F + random.nextFloat() * 0.2F);
                    if (level() instanceof ServerLevel server) {
                        server.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                                getX(), getY() + 0.25D, getZ(), 3, 0.15D, 0.1D, 0.15D, 0.0D);
                    }
                }
            }
        }
    }

    private void hatch(BHGeneratedCatalog.EntitySpec spec) {
        if (!(level() instanceof ServerLevel server)) {
            return;
        }
        var targetEntry = BHRegistries.ENTITIES.get(spec.hatchTarget());
        if (targetEntry == null) {
            discard();
            return;
        }
        BHCreatureEntity baby = targetEntry.get().create(server);
        if (baby != null) {
            baby.moveTo(getX(), getY(), getZ(), getYRot(), 0.0F);
            baby.setBaby(true);
            server.addFreshEntity(baby);
        }
        server.playSound(null, blockPosition(), SoundEvents.TURTLE_EGG_HATCH,
                SoundSource.NEUTRAL, 0.8F, 1.0F);
        server.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                getX(), getY() + 0.3D, getZ(), 6, 0.2D, 0.15D, 0.2D, 0.0D);
        discard();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("BHIncubationTicks", incubationTicks);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        incubationTicks = tag.getInt("BHIncubationTicks");
    }
}
