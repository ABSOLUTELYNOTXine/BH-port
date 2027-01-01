package com.absolutelynotxine.boh.entity;

import com.absolutelynotxine.boh.item.PrehistoricEggItem;
import com.absolutelynotxine.boh.entity.GranAlcaEntity;
import com.absolutelynotxine.boh.entity.AraEntity;
import com.absolutelynotxine.boh.entity.MaipEntity;
import com.absolutelynotxine.boh.entity.MicroraptorEntity;
import com.absolutelynotxine.boh.entity.LambeosaurusEntity;
import com.absolutelynotxine.boh.registry.ModEntityTypes;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

public final class PrehistoricEggProjectileEntity extends ThrowableItemProjectile {
    public PrehistoricEggProjectileEntity(EntityType<? extends PrehistoricEggProjectileEntity> type, Level level) {
        super(type, level);
    }

    public PrehistoricEggProjectileEntity(Level level, LivingEntity owner, ItemStack item) {
        super(ModEntityTypes.PREHISTORIC_EGG_PROJECTILE.get(), owner, level);
        this.setItem(item);
    }

    @Override
    protected Item getDefaultItem() {
        return Items.EGG;
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (this.level().isClientSide) {
            return;
        }

        if (this.getItem().getItem() instanceof PrehistoricEggItem eggItem
                && this.random.nextInt(8) == 0) {
            int count = this.random.nextInt(32) == 0 ? 4 : 1;
            EntityType<? extends Mob> hatchType = eggItem.getHatchType();
            for (int i = 0; i < count; i++) {
                Mob hatchling = hatchType.create(this.level());
                if (hatchling == null) {
                    continue;
                }
                hatchling.moveTo(
                        this.getX(),
                        this.getY() + 0.1D,
                        this.getZ(),
                        this.random.nextFloat() * 360.0F,
                        0.0F
                );
                if (hatchling instanceof AgeableMob ageable) {
                    ageable.setBaby(true);
                }
                if (hatchling instanceof GranAlcaEntity granAlca) {
                    granAlca.initializeHatchVariant();
                }
                if (hatchling instanceof PostosuchusEntity postosuchus) {
                    postosuchus.initializeHatchVariant();
                }
                if (hatchling instanceof StenonichusEntity stenonichus) {
                    stenonichus.initializeHatchVariant();
                }
                if (hatchling instanceof MaipEntity maip) {
                    maip.initializeHatchVariant();
                }
                if (hatchling instanceof LambeosaurusEntity lambeosaurus) {
                    lambeosaurus.initializeHatchVariant();
                }
                if (hatchling instanceof AraEntity ara) {
                    ara.initializeHatchVariant();
                }
                if (hatchling instanceof MicroraptorEntity microraptor) {
                    microraptor.initializeHatchVariant();
                }
                this.level().addFreshEntity(hatchling);
            }
        }

        this.level().broadcastEntityEvent(this, (byte) 3);
        this.discard();
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        Entity target = result.getEntity();
        if (target.isAlive()) {
            target.hurt(this.damageSources().thrown(this, this.getOwner()), 1.0F);
            target.push(
                    this.getDeltaMovement().x * 0.1D,
                    0.1D,
                    this.getDeltaMovement().z * 0.1D
            );
        }
    }
}
