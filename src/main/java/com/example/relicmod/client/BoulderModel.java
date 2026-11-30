package com.example.relicmod.client;

import com.example.relicmod.RelicMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

/** 울퉁불퉁한 큰 바위 모델: 중심 덩어리 + 비스듬히 튀어나온 4개의 돌조각 */
public class BoulderModel extends Model {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(new ResourceLocation(RelicMod.MODID, "boulder"), "main");
    public static final ResourceLocation TEXTURE =
            new ResourceLocation(RelicMod.MODID, "textures/entity/boulder.png");

    private final ModelPart root;

    public BoulderModel(ModelPart root) {
        super(RenderType::entityCutoutNoCull);
        this.root = root;
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        root.addOrReplaceChild("core",
                CubeListBuilder.create().texOffs(0, 0).addBox(-5.0F, -5.0F, -5.0F, 10.0F, 10.0F, 10.0F),
                PartPose.ZERO);
        root.addOrReplaceChild("chunk_top",
                CubeListBuilder.create().texOffs(0, 24).addBox(-3.0F, -7.5F, -2.0F, 6.0F, 4.0F, 5.0F),
                PartPose.rotation(0.3F, 0.5F, 0.2F));
        root.addOrReplaceChild("chunk_right",
                CubeListBuilder.create().texOffs(24, 24).addBox(3.0F, -2.0F, -4.0F, 5.0F, 5.0F, 6.0F),
                PartPose.rotation(0.2F, -0.4F, 0.3F));
        root.addOrReplaceChild("chunk_left",
                CubeListBuilder.create().texOffs(0, 36).addBox(-8.0F, 0.0F, -3.0F, 5.0F, 5.0F, 5.0F),
                PartPose.rotation(-0.3F, 0.2F, 0.4F));
        root.addOrReplaceChild("chunk_bottom",
                CubeListBuilder.create().texOffs(24, 38).addBox(-2.0F, 3.5F, 0.0F, 6.0F, 4.0F, 5.0F),
                PartPose.rotation(0.4F, 0.6F, -0.2F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight,
                               int packedOverlay, float red, float green, float blue, float alpha) {
        this.root.render(poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
