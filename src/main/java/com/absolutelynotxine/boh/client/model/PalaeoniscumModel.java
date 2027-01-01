package com.absolutelynotxine.boh.client.model;

import com.absolutelynotxine.boh.entity.PalaeoniscumEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public final class PalaeoniscumModel extends HierarchicalModel<PalaeoniscumEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath("boh", "palaeoniscum"),
            "main"
    );

    private final ModelPart root;
    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart jaw;
    private final ModelPart eyes;
    private final ModelPart fin1;
    private final ModelPart fin2;
    private final ModelPart fin3;
    private final ModelPart fin4;
    private final ModelPart tail1;
    private final ModelPart tail2;

    public PalaeoniscumModel(ModelPart root) {
        this.root = root;
        this.root.y = 24.0F;
        this.body = root.getChild("root");
        this.head = this.body.getChild("head");
        this.jaw = this.head.getChild("jaw");
        this.eyes = this.head.getChild("eyes");
        this.fin1 = this.body.getChild("fin1");
        this.fin2 = this.body.getChild("fin2");
        this.fin3 = this.body.getChild("fin3");
        this.fin4 = this.body.getChild("fin4");
        this.tail1 = this.body.getChild("tail1");
        this.tail2 = this.tail1.getChild("tail2");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition body = root.addOrReplaceChild(
                "root",
                CubeListBuilder.create()
                        .texOffs(30, 0).addBox(0.0F, 2.0F, -2.0F, 0.0F, 5.0F, 6.0F)
                        .texOffs(0, 0).addBox(-2.5F, -2.0F, -6.0F, 5.0F, 4.0F, 10.0F),
                PartPose.offset(0.0F, -6.0F, 0.0F)
        );

        body.addOrReplaceChild(
                "gill_left",
                CubeListBuilder.create().texOffs(32, 23)
                        .addBox(0.0F, -1.0F, 0.0F, 0.0F, 4.0F, 3.0F),
                PartPose.offsetAndRotation(-2.5F, -1.0F, -6.0F, 0.0F, -27.5F * Mth.DEG_TO_RAD, 0.0F)
        );
        body.addOrReplaceChild(
                "gill_right",
                CubeListBuilder.create().texOffs(34, 11)
                        .addBox(0.0F, -1.0F, 0.0F, 0.0F, 4.0F, 3.0F),
                PartPose.offsetAndRotation(2.5F, -1.0F, -6.0F, 0.0F, 27.5F * Mth.DEG_TO_RAD, 0.0F)
        );

        PartDefinition head = body.addOrReplaceChild(
                "head",
                CubeListBuilder.create().texOffs(14, 23)
                        .addBox(-1.5F, 0.0F, -5.0F, 3.0F, 2.0F, 6.0F),
                PartPose.offset(0.0F, -0.5F, -6.0F)
        );

        head.addOrReplaceChild(
                "jaw",
                CubeListBuilder.create().texOffs(0, 31)
                        .addBox(-1.5F, -1.0F, -4.0F, 3.0F, 1.0F, 5.0F),
                PartPose.offset(0.0F, 0.0F, 0.0F)
        );

        head.addOrReplaceChild(
                "eyes",
                CubeListBuilder.create()
                        .texOffs(34, 18).mirror().addBox(1.6F, -1.0F, -1.0F, 0.0F, 2.0F, 2.0F)
                        .texOffs(34, 18).addBox(-1.6F, -1.0F, -1.0F, 0.0F, 2.0F, 2.0F),
                PartPose.offset(0.0F, 1.0F, -3.0F)
        );

        body.addOrReplaceChild(
                "fin1",
                CubeListBuilder.create().texOffs(26, 31)
                        .addBox(0.0F, -4.0F, -1.0F, 0.0F, 4.0F, 4.0F),
                PartPose.offsetAndRotation(-2.5F, -2.0F, -5.0F, 0.0F, 0.0F, Mth.HALF_PI)
        );
        body.addOrReplaceChild(
                "fin2",
                CubeListBuilder.create().texOffs(26, 31).mirror()
                        .addBox(0.0F, -4.0F, -1.0F, 0.0F, 4.0F, 4.0F),
                PartPose.offsetAndRotation(2.5F, -2.0F, -5.0F, 0.0F, 0.0F, -Mth.HALF_PI)
        );
        body.addOrReplaceChild(
                "fin3",
                CubeListBuilder.create().texOffs(26, 31)
                        .addBox(0.0F, -4.0F, -1.0F, 0.0F, 4.0F, 4.0F),
                PartPose.offsetAndRotation(-2.5F, -2.0F, 2.0F, 0.0F, 0.0F, Mth.HALF_PI)
        );
        body.addOrReplaceChild(
                "fin4",
                CubeListBuilder.create().texOffs(26, 31).mirror()
                        .addBox(0.0F, -4.0F, -1.0F, 0.0F, 4.0F, 4.0F),
                PartPose.offsetAndRotation(2.5F, -2.0F, 2.0F, 0.0F, 0.0F, -Mth.HALF_PI)
        );

        PartDefinition tail1 = body.addOrReplaceChild(
                "tail1",
                CubeListBuilder.create()
                        .texOffs(14, 14).addBox(-1.5F, -1.0F, -1.0F, 3.0F, 2.0F, 7.0F)
                        .texOffs(16, 31).addBox(0.0F, -4.0F, 0.0F, 0.0F, 3.0F, 5.0F),
                PartPose.offset(0.0F, 0.0F, 4.0F)
        );
        tail1.addOrReplaceChild(
                "tail2",
                CubeListBuilder.create().texOffs(0, 14)
                        .addBox(0.0F, -5.0F, -1.0F, 0.0F, 10.0F, 7.0F),
                PartPose.offset(0.0F, 0.0F, 6.0F)
        );

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(PalaeoniscumEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        this.resetPose();
        float seconds = ageInTicks / 20.0F;

        if (!entity.isInWater()) {
            this.animateLand(seconds);
        } else if (entity.isSpecialIdling()) {
            this.animateSpecialIdle(entity.getSpecialIdleSeconds(ageInTicks - entity.tickCount));
        } else if (entity.getTarget() != null) {
            this.animateSwim(seconds);
            this.animateSwimAtTarget(entity);
        } else if (entity.getDeltaMovement().horizontalDistanceSqr() > 0.0004D) {
            this.animateSwim(seconds);
        } else {
            this.animateIdle(seconds);
        }

        if (entity.isAttackAnimating()) {
            this.animateAttack(entity.getAttackAnimationSeconds(ageInTicks - entity.tickCount));
        }

        this.body.yRot += entity.getRootYawLag() * Mth.DEG_TO_RAD;
        this.tail1.yRot += entity.getTail1YawLag() * Mth.DEG_TO_RAD;
        this.tail2.yRot += entity.getTail2YawLag() * Mth.DEG_TO_RAD;
    }

    private void resetPose() {
        this.body.setPos(0.0F, -6.0F, 0.0F);
        this.body.xRot = 0.0F;
        this.body.yRot = 0.0F;
        this.body.zRot = 0.0F;

        this.head.setPos(0.0F, -0.5F, -6.0F);
        this.head.xRot = 0.0F;
        this.head.yRot = 0.0F;
        this.head.zRot = 0.0F;

        this.jaw.xRot = 0.0F;
        this.jaw.yRot = 0.0F;
        this.jaw.zRot = 0.0F;

        this.eyes.xScale = 1.0F;
        this.eyes.yScale = 1.0F;
        this.eyes.zScale = 1.0F;

        this.fin1.xRot = this.fin1.yRot = this.fin1.zRot = 0.0F;
        this.fin2.xRot = this.fin2.yRot = this.fin2.zRot = 0.0F;
        this.fin3.xRot = this.fin3.yRot = this.fin3.zRot = 0.0F;
        this.fin4.xRot = this.fin4.yRot = this.fin4.zRot = 0.0F;
        this.tail1.xRot = this.tail1.yRot = this.tail1.zRot = 0.0F;
        this.tail2.xRot = this.tail2.yRot = this.tail2.zRot = 0.0F;
    }

    private void animateIdle(float seconds) {
        this.body.xRot = radians(-15.0F);
        this.body.yRot = radians(sinDegrees(seconds * 180.0F) * -5.0F);
        this.body.zRot = radians(sinDegrees(seconds * 180.0F + 90.0F) * 5.0F);

        this.head.xRot = radians(10.0F);
        this.head.yRot = radians(sinDegrees(seconds * 180.0F - 60.0F) * 5.0F);
        this.head.zRot = radians(sinDegrees(seconds * 180.0F + 60.0F) * -5.0F);

        this.jaw.xRot = radians(12.5F);
        this.eyes.yScale = 0.9F;

        this.fin1.xRot = radians(4.9469F);
        this.fin1.yRot = radians(12.5094F + sinDegrees(seconds * 180.0F) * -5.0F);
        this.fin1.zRot = radians(-45.2232F + sinDegrees(seconds * 180.0F + 150.0F) * -5.0F);

        this.fin2.xRot = radians(7.5F);
        this.fin2.yRot = radians(-10.0F + sinDegrees(seconds * 180.0F) * -5.0F);
        this.fin2.zRot = radians(45.0F + sinDegrees(seconds * 180.0F + 150.0F) * -5.0F);

        this.tail1.xRot = radians(-10.0F);
        this.tail1.yRot = radians(sinDegrees(seconds * 180.0F + 105.0F) * 10.0F);
        this.tail1.zRot = radians(sinDegrees(seconds * 180.0F + 195.0F) * -10.0F);

        this.tail2.yRot = radians(sinDegrees(seconds * 180.0F + 45.0F) * 15.0F);
        this.tail2.zRot = radians(sinDegrees(seconds * 180.0F + 135.0F) * -10.0F);

        this.fin3.xRot = radians(14.2227F);
        this.fin3.yRot = radians(18.2056F + sinDegrees(seconds * 180.0F) * -5.0F);
        this.fin3.zRot = radians(-45.053F + sinDegrees(seconds * 180.0F + 150.0F) * -5.0F);

        this.fin4.xRot = radians(12.4477F);
        this.fin4.yRot = radians(-17.8237F + sinDegrees(seconds * 180.0F) * -5.0F);
        this.fin4.zRot = radians(41.9336F + sinDegrees(seconds * 180.0F + 150.0F) * -5.0F);
    }

    private void animateSwim(float seconds) {
        float swimPhase = seconds * 360.0F / 0.75F;

        this.body.xRot = radians(sinDegrees(seconds * 180.0F) * 5.0F);
        this.body.yRot = radians(sinDegrees(swimPhase) * -10.0F);
        this.body.zRot = radians(sinDegrees(swimPhase + 90.0F) * 5.0F);
        this.body.x = sinDegrees(swimPhase - 120.0F) * 2.0F;
        this.body.y = -6.0F + sinDegrees(seconds * 180.0F - 90.0F) * -1.0F;
        this.body.z = sinDegrees(seconds * 60.0F);

        this.head.xRot = radians(sinDegrees(seconds * 180.0F - 60.0F) * -5.0F);
        this.head.yRot = radians(sinDegrees(swimPhase - 60.0F) * 10.0F);
        this.head.zRot = radians(sinDegrees(swimPhase + 60.0F) * -5.0F);

        this.jaw.xRot = radians(22.5F);
        this.eyes.yScale = 0.8F;

        this.fin1.xRot = radians(5.1498F);
        this.fin1.yRot = radians(12.4647F + sinDegrees(swimPhase - 120.0F) * -5.0F);
        this.fin1.zRot = radians(-61.6348F + sinDegrees(swimPhase + 90.0F) * -5.0F);

        this.fin2.xRot = radians(5.8385F);
        this.fin2.yRot = radians(sinDegrees(swimPhase - 120.0F) * 13.1335F);
        this.fin2.zRot = radians(61.0616F + sinDegrees(swimPhase + 90.0F) * -5.0F);

        this.tail1.yRot = radians(sinDegrees(swimPhase + 105.0F) * 20.0F);
        this.tail1.zRot = radians(sinDegrees(swimPhase + 195.0F) * -10.0F);

        this.tail2.xRot = radians(2.9002F);
        this.tail2.yRot = radians(-0.1902F + sinDegrees(swimPhase + 45.0F) * 30.0F);
        this.tail2.zRot = radians(sinDegrees(swimPhase + 135.0F) * -1.9617F);

        this.fin3.xRot = radians(5.1498F);
        this.fin3.yRot = radians(12.4647F + sinDegrees(swimPhase - 120.0F) * -5.0F);
        this.fin3.zRot = radians(-61.6348F + sinDegrees(swimPhase + 90.0F) * -5.0F);

        this.fin4.xRot = radians(5.8385F);
        this.fin4.yRot = radians(sinDegrees(swimPhase - 120.0F) * 13.1335F);
        this.fin4.zRot = radians(61.0616F + sinDegrees(swimPhase + 90.0F) * -5.0F);
    }

    private void animateSwimAtTarget(PalaeoniscumEntity entity) {
        float targetYaw = Mth.wrapDegrees(entity.getYHeadRot() - entity.yBodyRot);
        this.head.yRot += radians(-targetYaw * 0.2F);
        this.tail1.yRot += radians(targetYaw * 0.4F);
        this.tail2.yRot += radians(targetYaw * 0.2F);
        float targetPitch = Mth.clamp((float) (-entity.getDeltaMovement().y * 25.0F), -45.0F, 45.0F);
        this.body.xRot = Mth.lerp(0.25F, this.body.xRot, radians(targetPitch));
    }

    private void animateAttack(float seconds) {
        this.body.z += sampleCatmull(
                seconds,
                new float[]{0.0F, 0.125F, 0.25F, 0.75F},
                new float[]{0.0F, 1.0F, -1.0F, 0.0F}
        );

        this.head.xRot = radians(sampleCatmull(
                seconds,
                new float[]{0.0F, 0.125F, 0.1667F, 0.25F, 0.2917F, 0.3333F, 0.375F, 0.4167F, 0.5833F, 0.75F},
                new float[]{0.0F, -27.5F, 2.5F, 0.0F, 0.0F, 0.0F, 0.0F, 3.1461F, 19.2138F, 0.0F}
        ));
        this.head.yRot = radians(sampleCatmull(
                seconds,
                new float[]{0.0F, 0.125F, 0.1667F, 0.25F, 0.2917F, 0.3333F, 0.375F, 0.4167F, 0.5833F, 0.75F},
                new float[]{0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.8426F, 0.1226F, 0.0F}
        ));
        this.head.zRot = radians(sampleCatmull(
                seconds,
                new float[]{0.0F, 0.125F, 0.1667F, 0.25F, 0.2917F, 0.3333F, 0.375F, 0.4167F, 0.5833F, 0.75F},
                new float[]{0.0F, 0.0F, 0.0F, -15.0F, 0.0F, 0.0F, 15.0F, -0.0732F, -0.6185F, 0.0F}
        ));
        this.head.z -= sampleCatmull(
                seconds,
                new float[]{0.0F, 0.25F, 0.375F, 0.5833F, 0.75F},
                new float[]{0.0F, 1.0F, 0.74F, -0.76F, 0.0F}
        );

        this.jaw.xRot = radians(sampleCatmull(
                seconds,
                new float[]{0.0F, 0.125F, 0.25F, 0.5F, 0.625F, 0.6667F, 0.75F},
                new float[]{0.0F, 85.0F, 0.0F, 15.0F, 0.0F, 5.0F, 0.0F}
        ));
        this.eyes.xScale = sampleCatmull(
                seconds,
                new float[]{0.0417F, 0.125F, 0.25F, 0.5417F, 0.75F},
                new float[]{1.0F, 1.0F, 1.0F, 1.0F, 1.0F}
        );
        this.eyes.yScale = sampleCatmull(
                seconds,
                new float[]{0.0417F, 0.125F, 0.25F, 0.5417F, 0.75F},
                new float[]{1.0F, 0.9F, 0.0F, 0.4F, 1.0F}
        );
        this.eyes.zScale = sampleCatmull(
                seconds,
                new float[]{0.0417F, 0.125F, 0.25F, 0.5417F, 0.75F},
                new float[]{1.0F, 1.3F, 1.2F, 1.2F, 1.0F}
        );
    }

    private static float sampleCatmull(float time, float[] keyTimes, float[] values) {
        int count = keyTimes.length;
        if (count == 0 || count != values.length) {
            return 0.0F;
        }
        if (count == 1 || time <= keyTimes[0]) {
            return values[0];
        }
        int last = count - 1;
        if (time >= keyTimes[last]) {
            return values[last];
        }

        int right = 1;
        while (right < count && keyTimes[right] < time) {
            right++;
        }
        int left = right - 1;
        float leftTime = keyTimes[left];
        float rightTime = keyTimes[right];
        float span = Math.max(1.0E-5F, rightTime - leftTime);
        float u = Mth.clamp((time - leftTime) / span, 0.0F, 1.0F);
        float u2 = u * u;
        float u3 = u2 * u;

        int p0Index = Math.max(0, left - 1);
        int p3Index = Math.min(last, right + 1);
        float p0Time = keyTimes[p0Index];
        float p3Time = keyTimes[p3Index];
        float a = values[left];
        float b = values[right];
        float p0 = values[p0Index];
        float p3 = values[p3Index];
        float m0 = (b - p0) * span / Math.max(1.0E-5F, rightTime - p0Time);
        float m1 = (p3 - a) * span / Math.max(1.0E-5F, p3Time - leftTime);
        return (2.0F * u3 - 3.0F * u2 + 1.0F) * a
                + (u3 - 2.0F * u2 + u) * m0
                + (-2.0F * u3 + 3.0F * u2) * b
                + (u3 - u2) * m1;
    }

    private void animateLand(float seconds) {
        float time = seconds % 0.5F;
        this.body.xRot = radians(sample(time,
                new float[]{0.0F, 0.125F, 0.25F, 0.375F, 0.5F},
                new float[]{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}));
        this.body.yRot = radians(sample(time,
                new float[]{0.0F, 0.125F, 0.25F, 0.375F, 0.5F},
                new float[]{0.0F, 17.0312F, 17.5F, -10.0F, 0.0F}));
        this.body.zRot = radians(-90.0F);
        this.body.y = -6.0F + sample(time,
                new float[]{0.0F, 0.25F, 0.5F},
                new float[]{1.0F, 5.0F, 1.0F});

        this.head.yRot = radians(sample(time,
                new float[]{0.0F, 0.125F, 0.25F, 0.375F, 0.5F},
                new float[]{-20.0F, -14.69F, 30.0F, 22.5F, -20.0F}));

        this.jaw.xRot = radians(sample(time,
                new float[]{0.0F, 0.25F, 0.5F},
                new float[]{52.5F, 17.5F, 52.5F}));
        this.eyes.yScale = sample(time,
                new float[]{0.0F, 0.25F, 0.5F},
                new float[]{1.0F, 0.6F, 1.0F});

        this.fin1.zRot = radians(sample(time,
                new float[]{0.0F, 0.125F, 0.25F, 0.375F, 0.5F},
                new float[]{-85.0F, -72.5F, -40.0F, -88.75F, -85.0F}));
        this.fin2.zRot = radians(sample(time,
                new float[]{0.0F, 0.125F, 0.25F, 0.375F, 0.5F},
                new float[]{60.0F, 63.8191F, 137.5F, 128.1164F, 60.0F}));
        this.tail1.yRot = radians(sample(time,
                new float[]{0.0F, 0.125F, 0.25F, 0.375F, 0.5F},
                new float[]{0.0F, -26.25F, -12.5F, 17.5F, 0.0F}));
        this.tail2.yRot = radians(sample(time,
                new float[]{0.0F, 0.125F, 0.25F, 0.375F, 0.5F},
                new float[]{20.0F, -23.75F, -12.5F, 35.0F, 20.0F}));
        this.fin3.zRot = radians(sample(time,
                new float[]{0.0F, 0.125F, 0.25F, 0.375F, 0.5F},
                new float[]{-85.0F, -38.75F, -37.5F, -111.56F, -85.0F}));
        this.fin4.zRot = radians(sample(time,
                new float[]{0.0F, 0.25F, 0.5F},
                new float[]{60.0F, 137.5F, 60.0F}));
    }

    private void animateSpecialIdle(float time) {
        this.body.xRot = radians(sample(time,
                new float[]{0.0F, 0.5F, 1.5F, 1.7917F, 2.0F},
                new float[]{0.0F, -12.5F, 17.5F, 0.0F, 0.0F}));
        this.body.y = -6.0F + sample(time,
                new float[]{0.0F, 0.5F, 1.5F, 2.0F},
                new float[]{0.0F, 1.0F, -1.0F, 0.0F});

        this.head.xRot = radians(sample(time,
                new float[]{0.0F, 0.25F, 0.5417F, 1.5F, 1.75F, 2.0F},
                new float[]{0.0F, 25.0F, -20.0F, -35.0F, -55.0F, 0.0F}));
        this.jaw.xRot = radians(sample(time,
                new float[]{0.0F, 0.25F, 0.5F, 0.625F, 0.75F, 0.875F, 1.0F, 1.125F, 1.25F, 1.375F, 1.5F, 2.0F},
                new float[]{0.0F, 0.0F, 76.88F, 82.1583F, 84.0812F, 85.871F, 88.0828F, 90.7503F, 94.0173F, 97.9958F, 90.0F, 0.0F}));
        this.eyes.yScale = sample(time,
                new float[]{0.0F, 0.25F, 1.875F, 2.0F},
                new float[]{1.0F, 0.8F, 0.5F, 1.0F});

        this.fin1.zRot = radians(sample(time,
                new float[]{0.0F, 0.25F, 0.75F, 1.25F, 1.5F, 1.75F, 2.0F},
                new float[]{0.0F, -67.5F, -91.56F, 2.5F, 41.23F, -15.25F, 0.0F}));
        this.fin2.zRot = radians(sample(time,
                new float[]{0.0F, 0.25F, 0.75F, 1.25F, 1.5F, 1.75F, 2.0F},
                new float[]{0.0F, 72.5F, 91.56F, -7.5F, -37.8F, 9.68F, 0.0F}));
        this.tail1.xRot = radians(sample(time,
                new float[]{0.0F, 0.4167F, 0.8333F, 1.25F, 1.75F, 2.0F},
                new float[]{0.0F, 18.06F, -15.0F, -24.8559F, 10.9325F, 0.0F}));
        this.tail2.xRot = radians(sample(time,
                new float[]{0.0F, 0.25F, 0.5417F, 1.25F, 1.5F, 1.75F, 2.0F},
                new float[]{0.0F, -12.5F, 25.0F, 0.0F, -15.0F, 25.0F, 0.0F}));
        this.fin3.zRot = radians(sample(time,
                new float[]{0.0F, 0.625F, 1.25F, 1.625F, 2.0F},
                new float[]{0.0F, -60.0F, -64.7371F, 39.4199F, 0.0F}));
        this.fin4.zRot = radians(sample(time,
                new float[]{0.0F, 0.625F, 1.25F, 1.625F, 2.0F},
                new float[]{0.0F, 40.1212F, 58.4325F, -37.3899F, 0.0F}));
    }

    private static float sample(float time, float[] keyTimes, float[] values) {
        if (time <= keyTimes[0]) {
            return values[0];
        }
        int last = keyTimes.length - 1;
        if (time >= keyTimes[last]) {
            return values[last];
        }
        for (int i = 0; i < last; i++) {
            if (time <= keyTimes[i + 1]) {
                float span = keyTimes[i + 1] - keyTimes[i];
                float alpha = span <= 0.0F ? 0.0F : (time - keyTimes[i]) / span;
                return Mth.lerp(alpha, values[i], values[i + 1]);
            }
        }
        return values[last];
    }

    private static float sinDegrees(float angle) {
        return Mth.sin(angle * Mth.DEG_TO_RAD);
    }

    private static float radians(float degrees) {
        return degrees * Mth.DEG_TO_RAD;
    }

    @Override
    public ModelPart root() {
        return this.root;
    }
}
