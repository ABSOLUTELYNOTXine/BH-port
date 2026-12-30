package com.absolutelynotxine.boh.entity.control;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;

public final class SmoothMoveControl extends MoveControl {
    private final float turnRate;

    public SmoothMoveControl(Mob mob, float turnRate) {
        super(mob);
        this.turnRate = turnRate;
    }

    @Override
    public void tick() {
        if (this.operation != Operation.MOVE_TO) {
            super.tick();
            return;
        }

        this.operation = Operation.WAIT;

        double dx = this.wantedX - this.mob.getX();
        double dy = this.wantedY - this.mob.getY();
        double dz = this.wantedZ - this.mob.getZ();
        double distanceSqr = dx * dx + dy * dy + dz * dz;

        if (distanceSqr < 2.5E-7D) {
            this.mob.setSpeed(0.0F);
            this.mob.setZza(0.0F);
            return;
        }

        float targetYaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        this.mob.setYRot(Mth.approachDegrees(this.mob.getYRot(), targetYaw, this.turnRate));
        this.mob.setYHeadRot(Mth.approachDegrees(this.mob.getYHeadRot(), targetYaw, this.turnRate * 1.25F));
        this.mob.setSpeed((float) (this.speedModifier * this.mob.getAttributeValue(Attributes.MOVEMENT_SPEED)));

        if (dy > 0.5D && dx * dx + dz * dz < 1.0D && this.mob.onGround()) {
            this.mob.getJumpControl().jump();
        }
    }
}
