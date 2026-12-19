package com.example.relicmod.client;

import com.example.relicmod.RelicMod;
import com.example.relicmod.registry.ModEffects;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 속박(binding) 효과를 받은 대상의 몸을 쇠사슬 고리 3~4겹이 감고, 가운데에 자물쇠가 달려요.
 * 엔티티 렌더러와 상관없이(GeckoLib 몹 포함) 월드 렌더 단계에서 직접 그려요.
 */
@Mod.EventBusSubscriber(modid = RelicMod.MODID, value = Dist.CLIENT)
public class BindingChainRenderer {

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;
        Vec3 cam = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        boolean any = false;
        for (Entity e : level.entitiesForRendering()) {
            if (!(e instanceof LivingEntity living) || !living.isAlive() || !living.hasEffect(ModEffects.BINDING.get())) continue;
            if (living == mc.player && mc.options.getCameraType().isFirstPerson()) continue;   // 1인칭에서는 내 몸 사슬이 시야를 가려요
            if (living.distanceToSqr(cam) > 64.0D * 64.0D) continue;
            drawChains(mc, living, pose, buffers, event.getPartialTick(), cam);
            any = true;
        }
        if (any) buffers.endBatch();
    }

    private static void drawChains(Minecraft mc, LivingEntity e, PoseStack pose, MultiBufferSource buffers, float pt, Vec3 cam) {
        BlockState chainX = Blocks.CHAIN.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X);
        BlockState chainZ = Blocks.CHAIN.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Z);
        BlockRenderDispatcher blocks = mc.getBlockRenderer();
        double x = Mth.lerp(pt, e.xo, e.getX()) - cam.x;
        double y = Mth.lerp(pt, e.yo, e.getY()) - cam.y;
        double z = Mth.lerp(pt, e.zo, e.getZ()) - cam.z;
        int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(e.getX(), e.getY() + e.getBbHeight() * 0.5D, e.getZ()));
        float h = e.getBbHeight();
        float half = e.getBbWidth() * 0.5F + 0.08F;
        float len = half * 2.0F + 0.08F;
        int rings = h > 1.6F ? 4 : 3;
        pose.pushPose();
        pose.translate(x, y, z);
        for (int r = 0; r < rings; r++) {
            float ry = h * (0.14F + 0.72F * r / (rings - 1));
            pose.pushPose();
            pose.translate(0.0F, ry, 0.0F);
            pose.mulPose(Axis.YP.rotationDegrees(r * 31.0F));
            pose.mulPose(Axis.XP.rotationDegrees(r % 2 == 0 ? 6.0F : -6.0F));   // 비스듬히 감겨요
            segment(blocks, pose, buffers, chainX, 0.0F, -half, len, 0.55F, light);
            segment(blocks, pose, buffers, chainX, 0.0F, half, len, 0.55F, light);
            segment(blocks, pose, buffers, chainZ, -half, 0.0F, 0.55F, len, light);
            segment(blocks, pose, buffers, chainZ, half, 0.0F, 0.55F, len, light);
            pose.popPose();
        }
        pose.pushPose();   // 가운데 자물쇠
        pose.translate(0.0F, h * 0.5F, -half - 0.02F);
        pose.scale(0.22F, 0.22F, 0.22F);
        pose.translate(-0.5F, -0.5F, -0.5F);
        blocks.renderSingleBlock(Blocks.IRON_BLOCK.defaultBlockState(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
        pose.popPose();
    }

    private static void segment(BlockRenderDispatcher blocks, PoseStack pose, MultiBufferSource buffers, BlockState state,
                                float cx, float cz, float sx, float sz, int light) {
        pose.pushPose();
        pose.translate(cx, 0.0F, cz);
        pose.scale(sx, 0.55F, sz);
        pose.translate(-0.5F, -0.5F, -0.5F);
        blocks.renderSingleBlock(state, pose, buffers, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
