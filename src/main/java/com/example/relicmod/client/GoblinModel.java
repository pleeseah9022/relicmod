package com.example.relicmod.client;

import com.example.relicmod.RelicMod;
import com.example.relicmod.entity.AbstractGoblin;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/** 고블린(작은 체형)과 오크(덩치 큰 체형) 두 가지 모델을 제공하는 모델 클래스 */
public class GoblinModel<T extends AbstractGoblin> extends EntityModel<T> implements ArmedModel {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(new ResourceLocation(RelicMod.MODID, "goblin"), "main");
    public static final ModelLayerLocation ORC_LAYER =
            new ModelLayerLocation(new ResourceLocation(RelicMod.MODID, "orc"), "main");

    private final ModelPart root;
    private final ModelPart head;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;

    public GoblinModel(ModelPart root) {
        this.root = root;
        this.head = root.getChild("head");
        this.rightArm = root.getChild("right_arm");
        this.leftArm = root.getChild("left_arm");
        this.rightLeg = root.getChild("right_leg");
        this.leftLeg = root.getChild("left_leg");
    }

    /** 고블린: 큰 머리, 뾰족한 귀, 긴 매부리코, 구부정한 자세, 긴 팔 */
    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition head = root.addOrReplaceChild("head",
                CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F),
                PartPose.offset(0.0F, 8.5F, -1.0F));
        head.addOrReplaceChild("right_ear",
                CubeListBuilder.create().texOffs(32, 0).addBox(-4.0F, -1.5F, -0.5F, 4.0F, 3.0F, 1.0F),
                PartPose.offsetAndRotation(-4.0F, -4.0F, 0.0F, 0.0F, 0.0F, 0.5F));
        head.addOrReplaceChild("left_ear",
                CubeListBuilder.create().texOffs(44, 0).addBox(0.0F, -1.5F, -0.5F, 4.0F, 3.0F, 1.0F),
                PartPose.offsetAndRotation(4.0F, -4.0F, 0.0F, 0.0F, 0.0F, -0.5F));
        head.addOrReplaceChild("nose",
                CubeListBuilder.create().texOffs(32, 8).addBox(-1.0F, -4.0F, -6.0F, 2.0F, 3.0F, 2.0F),
                PartPose.ZERO);

        root.addOrReplaceChild("body",
                CubeListBuilder.create().texOffs(16, 16).addBox(-3.5F, 0.0F, -2.0F, 7.0F, 9.0F, 4.0F),
                PartPose.offset(0.0F, 8.0F, 0.0F));
        root.addOrReplaceChild("right_arm",
                CubeListBuilder.create().texOffs(40, 16).addBox(-2.0F, -1.0F, -1.5F, 3.0F, 9.0F, 3.0F),
                PartPose.offset(-4.5F, 9.5F, 0.0F));
        root.addOrReplaceChild("left_arm",
                CubeListBuilder.create().texOffs(40, 32).addBox(-1.0F, -1.0F, -1.5F, 3.0F, 9.0F, 3.0F),
                PartPose.offset(4.5F, 9.5F, 0.0F));
        root.addOrReplaceChild("right_leg",
                CubeListBuilder.create().texOffs(0, 16).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 7.0F, 3.0F),
                PartPose.offset(-2.0F, 17.0F, 0.0F));
        root.addOrReplaceChild("left_leg",
                CubeListBuilder.create().texOffs(0, 32).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 7.0F, 3.0F),
                PartPose.offset(2.0F, 17.0F, 0.0F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    /** 오크: 넓은 어깨와 굵은 팔, 작은 머리, 아래턱 송곳니, 어깨 갑옷 */
    public static LayerDefinition createOrcLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition head = root.addOrReplaceChild("head",
                CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F),
                PartPose.offset(0.0F, 8.0F, -2.0F));
        head.addOrReplaceChild("right_tusk",
                CubeListBuilder.create().texOffs(32, 0).addBox(-0.5F, -2.0F, -0.5F, 1.0F, 2.0F, 1.0F),
                PartPose.offset(-2.5F, -1.5F, -4.3F));
        head.addOrReplaceChild("left_tusk",
                CubeListBuilder.create().texOffs(32, 0).addBox(-0.5F, -2.0F, -0.5F, 1.0F, 2.0F, 1.0F),
                PartPose.offset(2.5F, -1.5F, -4.3F));
        head.addOrReplaceChild("right_ear",
                CubeListBuilder.create().texOffs(40, 0).addBox(-3.0F, -1.5F, -0.5F, 3.0F, 3.0F, 1.0F),
                PartPose.offsetAndRotation(-4.0F, -4.0F, 0.0F, 0.0F, 0.0F, 0.3F));
        head.addOrReplaceChild("left_ear",
                CubeListBuilder.create().texOffs(48, 0).addBox(0.0F, -1.5F, -0.5F, 3.0F, 3.0F, 1.0F),
                PartPose.offsetAndRotation(4.0F, -4.0F, 0.0F, 0.0F, 0.0F, -0.3F));

        root.addOrReplaceChild("body",
                CubeListBuilder.create().texOffs(16, 16).addBox(-5.0F, 0.0F, -3.0F, 10.0F, 9.0F, 6.0F),
                PartPose.offset(0.0F, 7.0F, 0.0F));

        PartDefinition rightArm = root.addOrReplaceChild("right_arm",
                CubeListBuilder.create().texOffs(48, 16).addBox(-3.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F),
                PartPose.offset(-6.0F, 9.0F, 0.0F));
        rightArm.addOrReplaceChild("right_pauldron",
                CubeListBuilder.create().texOffs(20, 40).addBox(-3.5F, -3.0F, -2.5F, 5.0F, 2.0F, 5.0F),
                PartPose.ZERO);
        PartDefinition leftArm = root.addOrReplaceChild("left_arm",
                CubeListBuilder.create().texOffs(48, 32).addBox(-1.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F),
                PartPose.offset(6.0F, 9.0F, 0.0F));
        leftArm.addOrReplaceChild("left_pauldron",
                CubeListBuilder.create().texOffs(20, 40).addBox(-1.5F, -3.0F, -2.5F, 5.0F, 2.0F, 5.0F),
                PartPose.ZERO);

        root.addOrReplaceChild("right_leg",
                CubeListBuilder.create().texOffs(0, 16).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 8.0F, 4.0F),
                PartPose.offset(-3.0F, 16.0F, 0.0F));
        root.addOrReplaceChild("left_leg",
                CubeListBuilder.create().texOffs(0, 32).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 8.0F, 4.0F),
                PartPose.offset(3.0F, 16.0F, 0.0F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        this.head.yRot = netHeadYaw * ((float) Math.PI / 180F);
        this.head.xRot = headPitch * ((float) Math.PI / 180F);

        this.rightLeg.xRot = Mth.cos(limbSwing * 0.6662F) * 1.4F * limbSwingAmount;
        this.leftLeg.xRot = Mth.cos(limbSwing * 0.6662F + (float) Math.PI) * 1.4F * limbSwingAmount;

        if (entity.isAggressive()) {
            this.rightArm.xRot = -1.5F + Mth.cos(ageInTicks * 0.6F) * 0.25F;
            this.leftArm.xRot = -1.5F - Mth.cos(ageInTicks * 0.6F) * 0.25F;
            this.rightArm.zRot = 0.1F;
            this.leftArm.zRot = -0.1F;
        } else {
            this.rightArm.xRot = Mth.cos(limbSwing * 0.6662F + (float) Math.PI) * 1.2F * limbSwingAmount;
            this.leftArm.xRot = Mth.cos(limbSwing * 0.6662F) * 1.2F * limbSwingAmount;
            this.rightArm.zRot = 0.05F + Mth.cos(ageInTicks * 0.09F) * 0.05F;
            this.leftArm.zRot = -0.05F - Mth.cos(ageInTicks * 0.09F) * 0.05F;
        }

        if (this.attackTime > 0.0F) {
            this.rightArm.xRot -= Mth.sin(this.attackTime * (float) Math.PI) * 1.2F;
        }
    }

    // 손에 든 아이템이 팔 위치에 그려지도록
    @Override
    public void translateToHand(HumanoidArm arm, PoseStack poseStack) {
        (arm == HumanoidArm.RIGHT ? this.rightArm : this.leftArm).translateAndRotate(poseStack);
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight,
                               int packedOverlay, float red, float green, float blue, float alpha) {
        this.root.render(poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
