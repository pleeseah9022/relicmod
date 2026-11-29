package com.example.relicmod.client;

import com.example.relicmod.RelicMod;
import com.example.relicmod.entity.Goblin;
import com.example.relicmod.registry.ModEntities;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = RelicMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientModEvents {

    @SubscribeEvent
    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(GoblinModel.LAYER, GoblinModel::createBodyLayer);
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.GOBLIN.get(), GoblinRenderer::new);
    }

    public static class GoblinRenderer extends MobRenderer<Goblin, GoblinModel> {
        private static final ResourceLocation TEXTURE =
                new ResourceLocation(RelicMod.MODID, "textures/entity/goblin.png");

        public GoblinRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new GoblinModel(ctx.bakeLayer(GoblinModel.LAYER)), 0.35f);
        }

        @Override
        public ResourceLocation getTextureLocation(Goblin entity) {
            return TEXTURE;
        }

        // 80% 크기
        @Override
        protected void scale(Goblin entity, PoseStack poseStack, float partialTick) {
            poseStack.scale(0.8f, 0.8f, 0.8f);
        }
    }
}
