package com.example.relicmod.client;

import com.example.relicmod.RelicMod;
import com.example.relicmod.entity.AbstractGoblin;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * 모든 고블린 종류가 함께 쓰는 GeckoLib 렌더러. 파일은 이름으로 자동 연결돼요:
 *  모델       assets/relicmod/geo/entity/<name>.geo.json
 *  텍스처     assets/relicmod/textures/entity/<name>.png
 *  애니메이션 assets/relicmod/animations/entity/<name>.animation.json
 */
public class GoblinGeoRenderer<T extends AbstractGoblin> extends GeoEntityRenderer<T> {

    public GoblinGeoRenderer(EntityRendererProvider.Context ctx, String name, float scale, float shadow) {
        super(ctx, new DefaultedEntityGeoModel<T>(new ResourceLocation(RelicMod.MODID, name), true));
        this.shadowRadius = shadow;
        this.withScale(scale);
    }
}
