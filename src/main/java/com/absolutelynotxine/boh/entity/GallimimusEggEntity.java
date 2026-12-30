package com.absolutelynotxine.boh.entity;

import com.absolutelynotxine.boh.registry.ModEntityTypes;
import com.absolutelynotxine.boh.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

public final class GallimimusEggEntity extends ItemEntity {
    private int stage;

    public GallimimusEggEntity(EntityType<? extends GallimimusEggEntity> type, Level level) {
        super(type, level);
        this.setItem(new ItemStack(ModItems.CONTENT_ITEMS.get("gallimimus_egg").get()));
    }

    @Override
    public void playerTouch(Player player) {
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide || this.tickCount % 20 != 0) {
            return;
        }

        BlockPos below = this.blockPosition().below();
        float chance = this.level().getBlockState(below).is(Blocks.MOSS_BLOCK) ? 0.05F : 0.0125F;
        if (this.random.nextFloat() >= chance) {
            return;
        }

        if (this.stage < 2) {
            this.stage++;
            this.level().playSound(null, this.blockPosition(), net.minecraft.sounds.SoundEvents.TURTLE_EGG_CRACK,
                    net.minecraft.sounds.SoundSource.BLOCKS, 0.35F, 0.9F + this.random.nextFloat() * 0.2F);
            return;
        }

        GallimimusEntity hatchling = ModEntityTypes.GALLIMIMUS.get().create(this.level());
        if (hatchling != null) {
            hatchling.setBaby(true);
            hatchling.moveTo(this.getX(), this.getY(), this.getZ(), this.getYRot(), 0.0F);
            this.level().addFreshEntity(hatchling);
        }
        this.level().playSound(null, this.blockPosition(), net.minecraft.sounds.SoundEvents.TURTLE_EGG_HATCH,
                net.minecraft.sounds.SoundSource.BLOCKS, 0.5F, 0.9F + this.random.nextFloat() * 0.2F);
        this.discard();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Stage", this.stage);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.stage = tag.getInt("Stage");
    }
}
