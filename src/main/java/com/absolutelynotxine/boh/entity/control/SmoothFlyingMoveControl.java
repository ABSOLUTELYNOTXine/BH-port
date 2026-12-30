package com.absolutelynotxine.boh.entity.control;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;

public final class SmoothFlyingMoveControl extends FlyingMoveControl {
    private final float maximumTurn;

    public SmoothFlyingMoveControl(Mob mob, int maxTurn, boolean hoversInPlace, float maximumTurn) {
        super(mob, maxTurn, hoversInPlace);
        this.maximumTurn = maximumTurn;
    }

    @Override
    protected float rotlerp(float current, float target, float maximumChange) {
        return Mth.approachDegrees(current, target, Math.min(maximumChange, this.maximumTurn));
    }
}
