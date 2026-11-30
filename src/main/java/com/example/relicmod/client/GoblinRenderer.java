package com.example.relicmod.client;

import com.example.relicmod.RelicMod;
import com.example.relicmod.entity.AbstractGoblin;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

/** 모든 고블린 종류가 쓰는 렌더러 (텍스처/크기/모델만 다름) */
public class GoblinRenderer<T extends AbstractGoblin> extends MobRenderer<T, GoblinModel<T>> {
    private final ResourceLocation texture;
    private final float scale;

    public GoblinRenderer(EntityRendererProvider.Context ctx, ModelLayerLocation layer,
                          String textureName, float scale, float shadow) {
        super(ctx, new GoblinModel<T>(ctx.bakeLayer(layer), layer == GoblinModel.ORC_LAYER), shadow);
        this.texture = new ResourceLocation(RelicMod.MODID, "textures/entity/" + textureName + ".png");
        this.scale = scale;
        this.addLayer(new GoblinHeldItemLayer<>(this, ctx.getItemInHandRenderer(),
                new WeaponModel(ctx.bakeLayer(WeaponModel.LAYER))));
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return texture;
    }

    @Override
    protected void scale(T entity, PoseStack poseStack, float partialTick) {
        poseStack.scale(scale, scale, scale);
    }
}
