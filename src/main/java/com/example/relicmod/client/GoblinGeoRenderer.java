package com.example.relicmod.client;

import com.example.relicmod.RelicMod;
import com.example.relicmod.entity.GoblinGeo;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * 파일 위치(이름으로 자동 연결돼요):
 *  모델       assets/relicmod/geo/entity/goblin_geo.geo.json
 *  텍스처     assets/relicmod/textures/entity/goblin_geo.png
 *  애니메이션 assets/relicmod/animations/entity/goblin_geo.animation.json
 */
public class GoblinGeoRenderer extends GeoEntityRenderer<GoblinGeo> {

    public GoblinGeoRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new DefaultedEntityGeoModel<>(new ResourceLocation(RelicMod.MODID, "goblin_geo"), true));
        this.shadowRadius = 0.45F;
        this.withScale(0.9F);
    }
}
