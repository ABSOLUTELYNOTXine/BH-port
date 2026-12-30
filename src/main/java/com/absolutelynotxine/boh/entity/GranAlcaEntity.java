package com.absolutelynotxine.boh.entity;

import com.absolutelynotxine.boh.entity.control.CreatureSwimmingMoveControl;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.Level;

public final class GranAlcaEntity extends GroundCreatureEntity {
    public GranAlcaEntity(EntityType<? extends GranAlcaEntity> type, Level level) {
        super(type, level);
        this.moveControl = new CreatureSwimmingMoveControl(this, 45, 7, 0.95F, 0.8F, true, 5.0F);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        AmphibiousPathNavigation navigation = new AmphibiousPathNavigation(this, level);
        navigation.setCanFloat(true);
        return navigation;
    }
}
