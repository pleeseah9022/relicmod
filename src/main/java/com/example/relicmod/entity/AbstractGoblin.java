package com.example.relicmod.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import com.example.relicmod.registry.ModSounds;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.UUID;

/** 모든 고블린 종류의 공통 부모 */
public abstract class AbstractGoblin extends Monster {
    @Nullable
    private UUID ownerId;      // 플레이어가 소환한 아군 고블린이면 주인
    private int lifespan = -1; // 소환된 고블린의 남은 수명(틱), -1이면 일반 고블린

    protected AbstractGoblin(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.setCanPickUpLoot(true); // 바닥 아이템을 주워 가요
    }

    // ---------------- 소환 / 아군 ----------------

    /** 소환된 고블린으로 만들어요. owner가 있으면 그 플레이어를 돕는 아군이 돼요 */
    public void makeSummoned(@Nullable UUID owner, int lifespanTicks) {
        this.ownerId = owner;
        this.lifespan = lifespanTicks;
        this.xpReward = 0;
        this.setCanPickUpLoot(false);
    }

    public boolean isSummoned() {
        return this.lifespan >= 0;
    }

    public boolean isAllied() {
        return this.ownerId != null;
    }

    @Nullable
    public UUID getOwnerId() {
        return this.ownerId;
    }

    @Nullable
    public Player getOwnerPlayer() {
        return this.ownerId == null ? null : this.level().getPlayerByUUID(this.ownerId);
    }

    @Override
    protected boolean shouldDropLoot() {
        return !this.isSummoned() && super.shouldDropLoot();
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.lifespan > 0 && !this.level().isClientSide && --this.lifespan == 0) {
            if (this.level() instanceof ServerLevel server) {
                server.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 0.6D, this.getZ(),
                        12, 0.3D, 0.4D, 0.3D, 0.03D);
            }
            this.discard(); // 수명이 다하면 연기와 함께 사라져요
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.ownerId != null) {
            tag.putUUID("RelicOwner", this.ownerId);
        }
        tag.putInt("RelicLifespan", this.lifespan);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.ownerId = tag.hasUUID("RelicOwner") ? tag.getUUID("RelicOwner") : null;
        this.lifespan = tag.contains("RelicLifespan") ? tag.getInt("RelicLifespan") : -1;
    }

    // ---------------- 타겟팅 ----------------

    /**
     * 한 마리가 맞으면 주변의 모든 고블린 종류가 같이 공격해요 (적대 고블린만).
     * 아군(소환)으로 만들어진 고블린은 플레이어를 노리지 않고, 몬스터를 노리며 주인을 따라다녀요.
     */
    protected void addPackTargets() {
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this) {
            @Override
            public boolean canUse() {
                return !AbstractGoblin.this.isAllied() && super.canUse();
            }
        }.setAlertOthers(AbstractGoblin.class));

        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<Player>(this, Player.class, true) {
            @Override
            public boolean canUse() {
                return !AbstractGoblin.this.isAllied() && super.canUse();
            }
        });

        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<Mob>(this, Mob.class, 10, true, false,
                e -> e instanceof Enemy && !(e instanceof AbstractGoblin)) {
            @Override
            public boolean canUse() {
                return AbstractGoblin.this.isAllied() && super.canUse();
            }
        });

        this.goalSelector.addGoal(2, new FollowOwnerGoal(this));
    }

    /** 아군 고블린이 주인에게서 멀어지면 따라가요 */
    static class FollowOwnerGoal extends Goal {
        private final AbstractGoblin mob;

        FollowOwnerGoal(AbstractGoblin mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            Player owner = mob.getOwnerPlayer();
            return mob.isAllied() && mob.getTarget() == null && owner != null
                    && mob.distanceToSqr(owner) > 64.0D;
        }

        @Override
        public boolean canContinueToUse() {
            Player owner = mob.getOwnerPlayer();
            return mob.getTarget() == null && owner != null && mob.distanceToSqr(owner) > 16.0D;
        }

        @Override
        public void tick() {
            Player owner = mob.getOwnerPlayer();
            if (owner == null) return;
            if (mob.distanceToSqr(owner) > 28.0D * 28.0D) {
                mob.teleportTo(owner.getX(), owner.getY(), owner.getZ()); // 너무 멀어지면 곁으로
            } else {
                mob.getNavigation().moveTo(owner, 1.2D);
            }
        }

        @Override
        public void stop() {
            mob.getNavigation().stop();
        }
    }

    // ---------------- 모델/레이어가 읽는 상태 ----------------

    /** 모델이 쓰는 팔 자세: 0 기본(할퀴기) / 1 투창 / 2 단검(웅크림) / 3 방망이 / 4 지팡이 */
    public int getArmStyle() {
        return 0;
    }

    /** 큰 공격/주문 전 예고 동작 중인지 (모델이 팔을 번쩍 들 때 사용) */
    public boolean isWindingUp() {
        return false;
    }

    /** 지금 하는 팔 휘두르기가 '던지기'인지 (false면 찌르기/베기) */
    public boolean isThrowSwing() {
        return false;
    }

    /** 허리를 숙여 바닥의 무언가를 줍는/소환하는 중인지 */
    public boolean isPickingUp() {
        return false;
    }

    /** 주술사의 시전 종류: 0 없음 / 1 투지 / 2 저주 / 3 소환 / 4 방어 */
    public int getCastType() {
        return 0;
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                        net.minecraft.world.entity.MobSpawnType reason,
                                        @Nullable SpawnGroupData data, @Nullable CompoundTag tag) {
        data = super.finalizeSpawn(level, difficulty, reason, data, tag);
        // 개체마다 속도가 달라요 (±10%) - 무리가 한 줄로 안 뭉치고 제각각 움직여요
        AttributeInstance speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.setBaseValue(speed.getBaseValue() * (0.9D + this.random.nextDouble() * 0.2D));
        }
        this.populateDefaultEquipmentSlots(level.getRandom(), difficulty);
        return data;
    }

    // ---------------- 목소리: 종류별로 voice~ 메서드만 바꾸면 돼요 ----------------

    private final float voiceBias = 0.92F + this.random.nextFloat() * 0.16F; // 개체마다 목소리 높낮이가 조금씩 달라요

    protected SoundEvent voiceAmbient() {
        return ModSounds.GOBLIN_AMBIENT.get();
    }

    protected SoundEvent voiceHurt() {
        return ModSounds.GOBLIN_HURT.get();
    }

    protected SoundEvent voiceDeath() {
        return ModSounds.GOBLIN_DEATH.get();
    }

    protected SoundEvent voiceAttack() {
        return ModSounds.GOBLIN_ATTACK.get();
    }

    /** 종류별 기본 음높이 (오크는 낮게, 주술사/단검은 약간 높게) */
    protected float voicePitch() {
        return 1.0F;
    }

    @Override
    public float getVoicePitch() {
        return this.voiceBias * this.voicePitch();
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.voiceAmbient();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return this.voiceHurt();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return this.voiceDeath();
    }

    // 공격할 때마다 기합 소리
    @Override
    public boolean doHurtTarget(Entity target) {
        this.playSound(this.voiceAttack(), 1.0F, this.getVoicePitch());
        return super.doHurtTarget(target);
    }
}
