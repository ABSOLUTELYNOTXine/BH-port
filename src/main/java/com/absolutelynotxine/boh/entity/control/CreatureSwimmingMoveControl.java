package com.absolutelynotxine.boh.entity.control;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl;

public final class CreatureSwimmingMoveControl extends SmoothSwimmingMoveControl {
    private final float maximumTurn;

    public CreatureSwimmingMoveControl(
            Mob mob,
            int maxTurnX,
            int maxTurnY,
            float inWaterSpeedModifier,
            float outsideWaterSpeedModifier,
            boolean applyGravity,
            float maximumTurn
    ) {
        super(mob, maxTurnX, maxTurnY, inWaterSpeedModifier, outsideWaterSpeedModifier, applyGravity);
        this.maximumTurn = maximumTurn;
    }

    @Override
    protected float rotlerp(float current, float target, float maximumChange) {
        return Mth.approachDegrees(current, target, Math.min(maximumChange, this.maximumTurn));
    }
}
