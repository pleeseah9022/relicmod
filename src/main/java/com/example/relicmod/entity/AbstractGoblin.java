package com.example.relicmod.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** 모든 고블린 종류의 공통 부모 */
public abstract class AbstractGoblin extends Monster {

    protected AbstractGoblin(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.setCanPickUpLoot(true); // 바닥 아이템을 주워 가요
    }

    /** 한 마리가 맞으면 주변의 모든 고블린 종류가 같이 공격해요 */
    protected void addPackTargets() {
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers(AbstractGoblin.class));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    /** 모델이 쓰는 팔 자세: 0 기본(할퀴기) / 1 투창 / 2 단검(웅크림) / 3 방망이 */
    public int getArmStyle() {
        return 0;
    }

    /** 큰 공격 전 예고 동작 중인지 (모델이 팔을 번쩍 들 때 사용) */
    public boolean isWindingUp() {
        return false;
    }

    /** 지금 하는 팔 휘두르기가 '던지기'인지 (false면 찌르기/베기) */
    public boolean isThrowSwing() {
        return false;
    }

    /** 허리를 숙여 바닥의 무언가를 줍는 중인지 */
    public boolean isPickingUp() {
        return false;
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                        MobSpawnType reason, @Nullable SpawnGroupData data,
                                        @Nullable CompoundTag tag) {
        data = super.finalizeSpawn(level, difficulty, reason, data, tag);
        // 개체마다 속도가 달라요 (±10%) - 무리가 한 줄로 안 뭉치고 제각각 움직여요
        AttributeInstance speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.setBaseValue(speed.getBaseValue() * (0.9D + this.random.nextDouble() * 0.2D));
        }
        this.populateDefaultEquipmentSlots(level.getRandom(), difficulty);
        return data;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return SoundEvents.PILLAGER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PILLAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.PILLAGER_DEATH;
    }
}
