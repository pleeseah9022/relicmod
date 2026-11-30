package com.example.relicmod.client;

import com.example.relicmod.entity.GoblinBrute;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** 오크 고블린 전용 렌더러: 일반 고블린 렌더러 + 바위 들어올리기 레이어 */
public class GoblinBruteRenderer extends GoblinRenderer<GoblinBrute> {

    public GoblinBruteRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, GoblinModel.ORC_LAYER, "goblin_brute", 1.3F, 0.8F);
        this.addLayer(new BoulderCarryLayer(this, new BoulderModel(ctx.bakeLayer(BoulderModel.LAYER))));
    }
}
