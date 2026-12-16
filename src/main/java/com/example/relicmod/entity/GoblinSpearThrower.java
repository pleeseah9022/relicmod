package com.example.relicmod.entity;

import com.example.relicmod.registry.ModItems;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.object.PlayState;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * 투창 고블린: 멀리서 창을 던지는 원거리 몹.
 * 플레이어가 5칸 안으로 오면 '잠깐' 물러나지만, 한 번 물러난 뒤에는 한참 동안 도망가지 않고
 * 그 자리에서 창을 던지거나 찔러 맞서요. (구석에 몰려도 도망 대신 싸워요)
 */
public class GoblinSpearThrower extends AbstractGoblin implements RangedAttackMob {
    private int fleeTicks;       // 지금 물러나는 중이면 > 0 (이 동안은 찌르지 않음)
    private int fleeCooldown = 40; // 물러난 뒤 다시 물러나기까지 기다리는 시간
    private int strafeTimer;
    private int strafeDir = 1;

    public GoblinSpearThrower(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 7;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 12.0)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 28.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new BackOffGoal(this));
        this.goalSelector.addGoal(2, new CloseJabGoal(this));
        this.goalSelector.addGoal(3, new RangedAttackGoal(this, 1.0D, 40, 14.0F));
        this.goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.9));
        this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8.0f));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        addPackTargets();
    }

    private static final EntityDataAccessor<Boolean> THROW_SWING =
            SynchedEntityData.defineId(GoblinSpearThrower.class, EntityDataSerializers.BOOLEAN);

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(THROW_SWING, false);
    }

    @Override
    public boolean isThrowSwing() {
        return this.entityData.get(THROW_SWING);
    }

    // 찌르기 휘두름은 '던지기'가 아니에요
    @Override
    public boolean doHurtTarget(Entity target) {
        this.entityData.set(THROW_SWING, false);
        return super.doHurtTarget(target);
    }

    @Override
    protected PlayState chooseAnimation(AnimationState<AbstractGoblin> state) {
        if (this.attackAnimTicks > 0 && this.isThrowSwing()) return play(state, "throw", HOLD);  // 창 던지기
        return super.chooseAnimation(state);
    }

    @Override
    public int getArmStyle() {
        return 1;
    }

    @Override
    public void aiStep() {
        if (this.fleeCooldown > 0) this.fleeCooldown--;

        // 던지는 사이사이 좌우로 어슬렁 (물러나는 중에는 제외)
        LivingEntity target = this.getTarget();
        if (target != null && this.isAggressive() && this.fleeTicks <= 0) {
            double dist = this.distanceTo(target);
            if (dist > 6.5D && dist < 14.0D) {
                if (--this.strafeTimer <= 0) {
                    this.strafeDir = this.random.nextBoolean() ? 1 : -1;
                    this.strafeTimer = 20 + this.random.nextInt(30);
                }
                this.getMoveControl().strafe(0.0F, 0.5F * this.strafeDir);
            }
        }
        super.aiStep();
    }

    @Override
    protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.GOBLIN_SPEAR.get()));
    }

    @Override
    public void performRangedAttack(LivingEntity target, float power) {
        GoblinSpear spear = new GoblinSpear(this.level(), this);
        spear.setBaseDamage(3.5D); // 던진 창 한 번에 약 6 피해
        double dx = target.getX() - this.getX();
        double dy = target.getY(0.3333333333333333D) - spear.getY();
        double dz = target.getZ() - this.getZ();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        spear.shoot(dx, dy + horizontal * 0.2D, dz, 1.6F,
                (float) (14 - this.level().getDifficulty().getId() * 4));
        this.entityData.set(THROW_SWING, true);
        this.swing(InteractionHand.MAIN_HAND);
        this.playSound(SoundEvents.TRIDENT_THROW, 1.0F, 1.0F / (this.getRandom().nextFloat() * 0.4F + 0.8F));
        this.level().addFreshEntity(spear);
    }

    /** 플레이어가 5칸 안이면 1~2초만 물러나고, 이후 4.5~8초는 도망치지 않아요 */
    static class BackOffGoal extends Goal {
        private final GoblinSpearThrower thrower;
        private Vec3 away;
        private int runTicks;

        BackOffGoal(GoblinSpearThrower thrower) {
            this.thrower = thrower;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = thrower.getTarget();
            if (target == null || !target.isAlive() || thrower.fleeCooldown > 0) return false;
            if (thrower.distanceToSqr(target) > 25.0D) return false; // 5칸 이내일 때만
            // 물러날 곳이 없으면(구석) 물러나지 않고 맞서 싸워요
            this.away = DefaultRandomPos.getPosAway(thrower, 9, 4, target.position());
            return this.away != null;
        }

        @Override
        public boolean canContinueToUse() {
            LivingEntity target = thrower.getTarget();
            return this.runTicks > 0 && target != null && target.isAlive();
        }

        @Override
        public void start() {
            this.runTicks = 25 + thrower.getRandom().nextInt(20);
            thrower.fleeTicks = this.runTicks;
            if (this.away != null) {
                thrower.getNavigation().moveTo(away.x, away.y, away.z, 1.3D);
            }
        }

        @Override
        public void tick() {
            this.runTicks--;
            thrower.fleeTicks = this.runTicks;
            if (thrower.getNavigation().isDone()) {
                this.runTicks = 0; // 목적지에 닿으면 바로 멈추고 맞서요
            }
        }

        @Override
        public void stop() {
            thrower.fleeTicks = 0;
            thrower.fleeCooldown = 90 + thrower.getRandom().nextInt(70);
            thrower.getNavigation().stop();
        }
    }

    /** 바짝 붙은 상대는 창으로 찔러요 (물러나는 중이 아닐 때만) */
    static class CloseJabGoal extends MeleeAttackGoal {
        private final GoblinSpearThrower thrower;

        CloseJabGoal(GoblinSpearThrower thrower) {
            super(thrower, 1.2D, false);
            this.thrower = thrower;
        }

        @Override
        public boolean canUse() {
            LivingEntity target = thrower.getTarget();
            return target != null && thrower.fleeTicks <= 0
                    && thrower.distanceToSqr(target) < 9.0D && super.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            LivingEntity target = thrower.getTarget();
            return target != null && thrower.fleeTicks <= 0
                    && thrower.distanceToSqr(target) < 16.0D && super.canContinueToUse();
        }
    }
}
