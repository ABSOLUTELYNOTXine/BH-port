package com.absolutelynotxine.boh.entity;

import com.absolutelynotxine.boh.registry.ModEntityTypes;
import com.absolutelynotxine.boh.registry.ModItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class FertileDodoEggEntity extends ItemEntity {
    private int incubationAge;

    public FertileDodoEggEntity(EntityType<? extends FertileDodoEggEntity> type, Level level) {
        super(type, level);
        this.setItem(new ItemStack(ModItems.CONTENT_ITEMS.get("dodo_egg").get()));
    }

    @Override
    public void playerTouch(Player player) {
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }

        this.incubationAge++;
        if (this.incubationAge < 600) {
            return;
        }

        DodoEntity hatchling = ModEntityTypes.DODO.get().create(this.level());
        if (hatchling != null) {
            hatchling.setBaby(true);
            hatchling.moveTo(this.getX(), this.getY(), this.getZ(), this.getYRot(), 0.0F);
            this.level().addFreshEntity(hatchling);
        }
        this.discard();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("IncubationAge", this.incubationAge);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.incubationAge = tag.getInt("IncubationAge");
    }
}
