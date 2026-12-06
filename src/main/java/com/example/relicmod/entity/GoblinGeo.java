package com.example.relicmod.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * 고블린 GeckoLib 3D 시험판: AI/능력은 기존 고블린(Goblin)과 같고, 모델/텍스처/애니메이션만
 * 작은 큐브 100여 개로 조각한 Blockbench 형식이에요 (Blockbench에서 열어 직접 다듬을 수 있어요).
 */
public class GoblinGeo extends Goblin implements GeoEntity {
    private static final String P = "animation.goblin_geo.";
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop(P + "idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop(P + "walk");
    private static final RawAnimation AGGRO_IDLE = RawAnimation.begin().thenLoop(P + "aggro_idle");
    private static final RawAnimation AGGRO_WALK = RawAnimation.begin().thenLoop(P + "aggro_walk");
    private static final RawAnimation ATTACK = RawAnimation.begin().thenPlay(P + "attack");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public GoblinGeo(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 4, this::predicate));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }

    private PlayState predicate(AnimationState<GoblinGeo> state) {
        GoblinGeo e = state.getAnimatable();
        if (e.swinging) return state.setAndContinue(ATTACK);   // 할퀴기
        boolean aggro = e.isAggressive();
        if (state.isMoving()) return state.setAndContinue(aggro ? AGGRO_WALK : WALK);
        return state.setAndContinue(aggro ? AGGRO_IDLE : IDLE);
    }
}
