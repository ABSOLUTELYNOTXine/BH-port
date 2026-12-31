package com.notxine.boh;

import com.notxine.boh.generated.BHGeneratedCatalog;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.EntityHitResult;

public final class BHThrownEggEntity extends ThrowableItemProjectile {
    public BHThrownEggEntity(EntityType<? extends BHThrownEggEntity> type, Level level) {
        super(type, level);
    }

    public BHThrownEggEntity(EntityType<? extends BHThrownEggEntity> type, Level level, LivingEntity shooter) {
        super(type, shooter, level);
    }

    public String getSpeciesId() {
        return BuiltInRegistries.ENTITY_TYPE.getKey(getType()).getPath();
    }

    private BHGeneratedCatalog.EntitySpec getSpec() {
        BHGeneratedCatalog.EntitySpec spec = BHGeneratedCatalog.entity(getSpeciesId());
        return spec;
    }

    @Override
    protected Item getDefaultItem() {
        BHGeneratedCatalog.EntitySpec spec = getSpec();
        if (spec != null && !spec.projectileItem().isEmpty()) {
            var item = BHRegistries.REGISTERED_ITEMS.get(spec.projectileItem());
            if (item != null) {
                return item.get();
            }
        }
        return Items.EGG;
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (level().isClientSide) {
            return;
        }
        BHGeneratedCatalog.EntitySpec spec = getSpec();
        if (spec == null || spec.impactDamage() <= 0.0F) {
            return;
        }
        DamageSource source = damageSources().thrown(this, getOwner());
        result.getEntity().hurt(source, spec.impactDamage());
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (level().isClientSide) {
            return;
        }
        BHGeneratedCatalog.EntitySpec spec = getSpec();
        if (spec != null && !spec.spawnTarget().isEmpty()) {
            spawnHatchlings(spec);
        }
        discard();
    }

    private void spawnHatchlings(BHGeneratedCatalog.EntitySpec spec) {
        var targetEntry = BHRegistries.ENTITIES.get(spec.spawnTarget());
        if (targetEntry == null) {
            return;
        }

        int count = 0;
        if (spec.firstSpawnChance() > 0 && random.nextInt(100) < spec.firstSpawnChance()) {
            count = Math.max(0, spec.firstSpawnCount());
        } else if (spec.secondSpawnChance() > 0 && random.nextInt(100) < spec.secondSpawnChance()) {
            count = Math.max(0, spec.secondSpawnCount());
        }

        EntityType<BHCreatureEntity> targetType = targetEntry.get();
        for (int i = 0; i < count; i++) {
            BHCreatureEntity hatchling = targetType.create(level());
            if (hatchling == null) {
                continue;
            }
            double spreadX = (random.nextDouble() - 0.5D) * 0.65D;
            double spreadZ = (random.nextDouble() - 0.5D) * 0.65D;
            hatchling.moveTo(getX() + spreadX, getY(), getZ() + spreadZ,
                    random.nextFloat() * 360.0F, 0.0F);
            hatchling.setBaby(true);
            level().addFreshEntity(hatchling);
        }
    }
}
