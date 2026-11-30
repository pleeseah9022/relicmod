package com.example.relicmod.entity;

import com.example.relicmod.ai.CircleStrafeGoal;
import com.example.relicmod.registry.ModItems;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * 단검 고블린
 *  - 근접: 견제하며 접근 → 3번 찌르면 잠깐 도망
 *  - 원거리: 거리를 두면 단검을 던짐
 *  - 체력 1/3 이하: 정해진 시간 없이 자유롭게 도망 다니며 단검만 던짐
 */
public class GoblinRogue extends AbstractGoblin {
    private int fleeTicks;
    private int hitsLanded;
    private int throwCooldown = 40;

    public GoblinRogue(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 7;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 14.0)
                .add(Attributes.ATTACK_DAMAGE, 4.0)
                .add(Attributes.MOVEMENT_SPEED, 0.42)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    public boolean isLowHealth() {
        return this.getHealth() <= this.getMaxHealth() / 3.0F;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new LowHealthFleeGoal(this, 1.5D));
        this.goalSelector.addGoal(2, new FleeAfterHitGoal(this, 1.4D));
        this.goalSelector.addGoal(3, new ThrowDaggerGoal(this));
        this.goalSelector.addGoal(4, new CircleStrafeGoal(this, 1.3D, 3.0D, 9.0D));
        this.goalSelector.addGoal(5, new MeleeAttackGoal(this, 1.35, false));
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.9));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8.0f));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        addPackTargets();
    }

    private static final EntityDataAccessor<Boolean> THROW_SWING =
            SynchedEntityData.defineId(GoblinRogue.class, EntityDataSerializers.BOOLEAN);

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(THROW_SWING, false);
    }

    @Override
    public boolean isThrowSwing() {
        return this.entityData.get(THROW_SWING);
    }

    @Override
    public int getArmStyle() {
        return 2;
    }

    @Override
    protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.GOBLIN_DAGGER.get()));
    }

    @Override
    public void aiStep() {
        if (this.throwCooldown > 0) {
            this.throwCooldown--;
        }
        super.aiStep();
    }

    // 3번 찌르면 1.5~3초 동안 도망쳐요
    @Override
    public boolean doHurtTarget(Entity target) {
        this.entityData.set(THROW_SWING, false); // 베기
        boolean hit = super.doHurtTarget(target);
        if (hit) {
            this.hitsLanded++;
            if (this.hitsLanded >= 3) {
                this.hitsLanded = 0;
                this.fleeTicks = 30 + this.random.nextInt(25);
            }
        }
        return hit;
    }

    private LivingEntity getThreat() {
        return this.getTarget() != null ? this.getTarget() : this.getLastHurtByMob();
    }

    private void throwDagger(LivingEntity target) {
        GoblinThrownDagger dagger = new GoblinThrownDagger(this.level(), this);
        double dx = target.getX() - this.getX();
        double dy = target.getY(0.3333333333333333D) - dagger.getY();
        double dz = target.getZ() - this.getZ();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        dagger.shoot(dx, dy + horizontal * 0.15D, dz, 1.6F,
                (float) (10 - this.level().getDifficulty().getId() * 3));
        this.entityData.set(THROW_SWING, true); // 던지기
        this.swing(InteractionHand.MAIN_HAND);
        this.playSound(SoundEvents.ARROW_SHOOT, 1.0F, 1.4F);
        this.level().addFreshEntity(dagger);
    }

    /** 거리를 두고 있으면 단검을 던져요 (다른 이동과 동시에 가능) */
    static class ThrowDaggerGoal extends Goal {
        private final GoblinRogue mob;

        ThrowDaggerGoal(GoblinRogue mob) {
            this.mob = mob;
            this.setFlags(EnumSet.noneOf(Goal.Flag.class));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = mob.getTarget();
            if (target == null || !target.isAlive() || mob.throwCooldown > 0) return false;
            double dist = mob.distanceTo(target);
            if (dist < 5.0D || dist > 12.0D || !mob.hasLineOfSight(target)) return false;
            // 체력이 낮을수록 던지는 데 집중해요
            return mob.getRandom().nextInt(mob.isLowHealth() ? 4 : 12) == 0;
        }

        @Override
        public boolean canContinueToUse() {
            return false;
        }

        @Override
        public void start() {
            LivingEntity target = mob.getTarget();
            if (target == null) return;
            mob.getLookControl().setLookAt(target, 60.0F, 60.0F);
            mob.throwDagger(target);
            mob.throwCooldown = 50 + mob.getRandom().nextInt(50);
        }
    }

    /** 체력 1/3 이하: 시간 제한 없이 위협에게서 이리저리 멀어지는 자유 도망 */
    static class LowHealthFleeGoal extends Goal {
        private final GoblinRogue mob;
        private final double speed;
        private Vec3 away;

        LowHealthFleeGoal(GoblinRogue mob, double speed) {
            this.mob = mob;
            this.speed = speed;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (!mob.isLowHealth()) return false;
            LivingEntity threat = mob.getThreat();
            if (threat == null || !threat.isAlive() || mob.distanceTo(threat) >= 20.0F) return false;
            // 도망칠 곳이 없으면(구석에 몰리면) 도망을 포기하고 맞서 싸워요
            this.away = DefaultRandomPos.getPosAway(mob, 16, 7, threat.position());
            return this.away != null;
        }

        @Override
        public boolean canContinueToUse() {
            LivingEntity threat = mob.getThreat();
            return mob.isLowHealth() && threat != null && threat.isAlive() && mob.distanceTo(threat) < 24.0F;
        }

        @Override
        public void start() {
            if (this.away != null) {
                mob.getNavigation().moveTo(away.x, away.y, away.z, speed);
            }
        }

        @Override
        public void tick() {
            // 도착했거나 가끔씩 방향을 바꿔서 제멋대로 도망쳐요
            if (mob.getNavigation().isDone() || mob.getRandom().nextInt(50) == 0) {
                LivingEntity threat = mob.getThreat();
                if (threat != null) {
                    Vec3 pos = DefaultRandomPos.getPosAway(mob, 16, 7, threat.position());
                    if (pos != null) {
                        mob.getNavigation().moveTo(pos.x, pos.y, pos.z, speed);
                    }
                }
            }
            if (mob.getRandom().nextInt(40) == 0) {
                mob.getJumpControl().jump();
            }
        }
    }

    /** 3번 찌른 뒤 잠깐 도망 */
    static class FleeAfterHitGoal extends Goal {
        private final GoblinRogue mob;
        private final double speed;

        FleeAfterHitGoal(GoblinRogue mob, double speed) {
            this.mob = mob;
            this.speed = speed;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (mob.getThreat() == null) {
                mob.fleeTicks = 0;
                return false;
            }
            return mob.fleeTicks > 0;
        }

        @Override
        public boolean canContinueToUse() {
            return mob.getThreat() != null && mob.fleeTicks > 0;
        }

        @Override
        public void start() {
            runAway();
        }

        @Override
        public void tick() {
            mob.fleeTicks--;
            if (mob.getNavigation().isDone()) {
                runAway();
            }
        }

        private void runAway() {
            LivingEntity threat = mob.getThreat();
            if (threat == null) return;
            Vec3 away = DefaultRandomPos.getPosAway(mob, 10, 5, threat.position());
            if (away != null) {
                mob.getNavigation().moveTo(away.x, away.y, away.z, speed);
            }
        }
    }
}
