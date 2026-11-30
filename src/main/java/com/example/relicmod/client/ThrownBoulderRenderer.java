package com.example.relicmod.client;

import com.example.relicmod.entity.ThrownBoulder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** 날아가는 바위: 묵직하게 굴러가듯 3축으로 회전해요 */
public class ThrownBoulderRenderer extends EntityRenderer<ThrownBoulder> {
    private final BoulderModel model;

    public ThrownBoulderRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.model = new BoulderModel(ctx.bakeLayer(BoulderModel.LAYER));
        this.shadowRadius = 0.4F;
    }

    @Override
    public void render(ThrownBoulder entity, float entityYaw, float partialTicks, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        float age = entity.tickCount + partialTicks;
        poseStack.pushPose();
        poseStack.translate(0.0F, 0.45F, 0.0F);
        poseStack.mulPose(Axis.XP.rotationDegrees(age * 18.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(age * 11.0F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(age * 7.0F));
        poseStack.scale(1.6F, 1.6F, 1.6F);
        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(BoulderModel.TEXTURE));
        this.model.renderToBuffer(poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
        poseStack.popPose();
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(ThrownBoulder entity) {
        return BoulderModel.TEXTURE;
    }
}
