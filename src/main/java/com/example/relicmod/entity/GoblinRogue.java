package com.example.relicmod.entity;

import com.example.relicmod.ai.CircleStrafeGoal;
import com.example.relicmod.registry.ModItems;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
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
 * 단검 고블린: 치고 빠지는 근접 암살자 (던지기 없음)
 *  - 타겟 주위를 맴돌다 덮쳐서 빠르게 벤다
 *  - 도망은 '정해진 규칙' 없이 처음부터 자유롭게:
 *      · 벤 직후 가끔 (체력이 낮으면 거의 항상, 더 오래) 빠져요
 *      · 맞았을 때 가끔 빠져요
 *      · 싸우다 말고 불쑥 몸을 빼는 페인트도 해요
 *    빠지는 방향, 길이, 속도는 매번 달라요
 */
public class GoblinRogue extends AbstractGoblin {
    private int fleeTicks;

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
        this.goalSelector.addGoal(1, new FreeFleeGoal(this, 1.45D));
        this.goalSelector.addGoal(2, new CircleStrafeGoal(this, 1.3D, 3.0D, 9.0D));
        this.goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.35, false));
        this.goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.9));
        this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8.0f));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        addPackTargets();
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
        // 바짝 붙어 싸우다가 가끔 불쑥 몸을 빼요 (페인트)
        LivingEntity target = this.getTarget();
        if (target != null && this.fleeTicks <= 0 && this.distanceToSqr(target) < 16.0D
                && this.random.nextInt(70) == 0) {
            this.fleeTicks = 12 + this.random.nextInt(20);
        }
        super.aiStep();
    }

    // 벤 직후 확률적으로 빠져요 (체력이 낮을수록 확실하고 오래)
    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit) {
            if (this.isLowHealth()) {
                this.fleeTicks = 40 + this.random.nextInt(40);
            } else if (this.random.nextFloat() < 0.6F) {
                this.fleeTicks = 15 + this.random.nextInt(35);
            }
        }
        return hit;
    }

    // 플레이어에게 맞으면 가끔 놀라서 빠져요
    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean result = super.hurt(source, amount);
        if (result && source.getEntity() instanceof Player && this.random.nextInt(3) == 0) {
            this.fleeTicks = Math.max(this.fleeTicks, 20 + this.random.nextInt(30));
        }
        return result;
    }

    private LivingEntity getThreat() {
        return this.getTarget() != null ? this.getTarget() : this.getLastHurtByMob();
    }

    /** 위협에게서 이리저리 멀어지는 자유 도망 (매번 다른 방향/거리/속도) */
    static class FreeFleeGoal extends Goal {
        private final GoblinRogue mob;
        private final double speed;
        private Vec3 away;

        FreeFleeGoal(GoblinRogue mob, double speed) {
            this.mob = mob;
            this.speed = speed;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            LivingEntity threat = mob.getThreat();
            if (threat == null) {
                mob.fleeTicks = 0;
                return false;
            }
            if (mob.fleeTicks <= 0) return false;
            // 도망칠 곳이 없으면(구석에 몰리면) 도망을 포기하고 맞서 싸워요
            this.away = pickSpot(threat);
            if (this.away == null) {
                mob.fleeTicks = 0;
                return false;
            }
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return mob.getThreat() != null && mob.fleeTicks > 0;
        }

        @Override
        public void start() {
            moveTo(this.away);
        }

        @Override
        public void tick() {
            mob.fleeTicks--;
            LivingEntity threat = mob.getThreat();
            // 도착했거나 가끔씩 방향을 바꿔서 제멋대로 도망쳐요
            if (threat != null && (mob.getNavigation().isDone() || mob.getRandom().nextInt(25) == 0)) {
                Vec3 spot = pickSpot(threat);
                if (spot != null) {
                    moveTo(spot);
                }
            }
            if (mob.getRandom().nextInt(35) == 0) {
                mob.getJumpControl().jump();
            }
        }

        @Override
        public void stop() {
            mob.getNavigation().stop();
        }

        private Vec3 pickSpot(LivingEntity threat) {
            return DefaultRandomPos.getPosAway(mob, 8 + mob.getRandom().nextInt(6), 5, threat.position());
        }

        private void moveTo(Vec3 pos) {
            double s = this.speed * (0.9D + mob.getRandom().nextDouble() * 0.4D);
            mob.getNavigation().moveTo(pos.x, pos.y, pos.z, s);
        }
    }
}
