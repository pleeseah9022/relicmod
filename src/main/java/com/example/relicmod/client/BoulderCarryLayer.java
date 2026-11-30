package com.example.relicmod.client;

import com.example.relicmod.entity.GoblinBrute;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;

/**
 * 오크 고블린 앞 땅에서 바위가 솟아오르고(1단계) → 머리 위로 번쩍 들리는(2단계) 모습을 그려요.
 * 좌표는 모델 공간(아래가 +y, 앞이 -z)이고 발바닥이 y=1.5예요.
 */
public class BoulderCarryLayer extends RenderLayer<GoblinBrute, GoblinModel<GoblinBrute>> {
    private final BoulderModel boulder;

    public BoulderCarryLayer(RenderLayerParent<GoblinBrute, GoblinModel<GoblinBrute>> parent, BoulderModel boulder) {
        super(parent);
        this.boulder = boulder;
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, GoblinBrute entity,
                       float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        int stage = entity.getBoulderStage();
        if (stage == 0) return;

        float time = (float) (entity.level().getGameTime() - entity.getBoulderStart()) + partialTicks;
        float duration = stage == 1 ? 18.0F : 16.0F;
        float progress = Mth.clamp(time / duration, 0.0F, 1.0F);
        float ease = 1.0F - (1.0F - progress) * (1.0F - progress); // 처음엔 빠르게, 끝에서 천천히

        float y;
        float z;
        if (stage == 1) {
            y = Mth.lerp(ease, 1.75F, 1.0F);        // 땅속에서 지면 위로 솟아오름
            z = -1.15F;
        } else {
            y = Mth.lerp(ease, 1.0F, -0.85F);       // 지면에서 머리 위로
            z = Mth.lerp(ease, -1.15F, -0.2F);      // 앞에서 머리 위쪽으로 당겨 옴
        }

        poseStack.pushPose();
        poseStack.translate(0.0F, y, z);
        // 힘겹게 들어 올리는 느낌의 떨림
        poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.sin(time * 1.5F) * (stage == 2 ? 4.0F : 2.0F)));
        poseStack.mulPose(Axis.YP.rotationDegrees(stage == 2 ? ease * 25.0F : 0.0F));
        poseStack.scale(1.6F, 1.6F, 1.6F);
        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(BoulderModel.TEXTURE));
        this.boulder.renderToBuffer(poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
        poseStack.popPose();
    }
}
