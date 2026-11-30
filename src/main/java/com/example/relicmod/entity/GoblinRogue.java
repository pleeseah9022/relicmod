package com.example.relicmod.entity;

import com.example.relicmod.ai.CircleStrafeGoal;
import com.example.relicmod.registry.ModItems;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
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
 * 단검 고블린: 대쉬로 치고 대쉬로 빠지는 근접 암살자 (던지기 없음)
 *  - 타겟 주위를 맴돌다가, 잠깐 몸을 낮추고(0.4초) → 대쉬로 돌진해 베요
 *  - 벤 뒤에는 뒤로 대쉬해서 빠지고, 이어서 자유롭게 도망 다녀요
 *  - 빠지는 건 확률적이에요: 벤 직후, 맞았을 때, 싸우다 불쑥 (체력이 낮으면 더 확실하고 오래)
 */
public class GoblinRogue extends AbstractGoblin {
    private int fleeTicks;
    private int dashCooldown = 40;
    private int dashHitTicks;
    private int retreatCooldown;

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
        this.goalSelector.addGoal(2, new DashStrikeGoal(this));
        this.goalSelector.addGoal(3, new CircleStrafeGoal(this, 1.3D, 3.0D, 9.0D));
        this.goalSelector.addGoal(4, new MeleeAttackGoal(this, 1.35, false));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.9));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0f));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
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
        if (this.dashCooldown > 0) this.dashCooldown--;
        if (this.retreatCooldown > 0) this.retreatCooldown--;

        LivingEntity target = this.getTarget();

        // 대쉬 중에 상대와 닿으면 그 자리에서 베고, 곧바로 뒤로 대쉬해서 빠져요
        if (this.dashHitTicks > 0) {
            this.dashHitTicks--;
            if (target != null && this.distanceToSqr(target) < 3.5D) {
                this.dashHitTicks = 0;
                this.swing(InteractionHand.MAIN_HAND);
                this.doHurtTarget(target);
                this.fleeTicks = Math.max(this.fleeTicks, 18 + this.random.nextInt(22));
                this.dashAway(target);
            }
        }

        // 바짝 붙어 싸우다가 가끔 불쑥 몸을 빼요 (페인트)
        if (target != null && this.fleeTicks <= 0 && this.distanceToSqr(target) < 16.0D
                && this.random.nextInt(70) == 0) {
            this.fleeTicks = 12 + this.random.nextInt(20);
        }
        super.aiStep();
    }

    // 벤 직후 확률적으로 대쉬로 빠져요 (체력이 낮을수록 확실하고 오래)
    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit) {
            boolean low = this.isLowHealth();
            if (low || this.random.nextFloat() < 0.6F) {
                this.fleeTicks = low ? 40 + this.random.nextInt(40) : 15 + this.random.nextInt(35);
                if (target instanceof LivingEntity living && (low || this.random.nextFloat() < 0.7F)) {
                    this.dashAway(living);
                }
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

    /** 타겟을 향해 대쉬: 짧게 솟구쳐 곧게 돌진 (약 4~5칸) */
    private void dash(LivingEntity target) {
        Vec3 dir = target.position().subtract(this.position());
        dir = new Vec3(dir.x, 0.0D, dir.z);
        if (dir.lengthSqr() < 1.0E-4D) return;
        dir = dir.normalize();
        this.setDeltaMovement(dir.x * 0.95D, 0.2D, dir.z * 0.95D);
        this.hasImpulse = true;
        this.dashHitTicks = 12; // 이 시간 안에 닿으면 베요
        this.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 1.4F);
        puff();
    }

    /** 위협에게서 반대로 대쉬 (정확히 반대가 아니라 좌우로 살짝 틀어서) */
    private void dashAway(LivingEntity from) {
        if (this.retreatCooldown > 0) return;
        Vec3 away = this.position().subtract(from.position());
        away = new Vec3(away.x, 0.0D, away.z);
        if (away.lengthSqr() < 1.0E-4D) return;
        away = away.normalize();
        double rot = (this.random.nextDouble() - 0.5D) * 0.9D;
        double cos = Math.cos(rot);
        double sin = Math.sin(rot);
        away = new Vec3(away.x * cos - away.z * sin, 0.0D, away.x * sin + away.z * cos);
        this.setDeltaMovement(away.x, 0.22D, away.z);
        this.hasImpulse = true;
        this.retreatCooldown = 30;
        this.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.8F, 1.7F);
        puff();
    }

    private void puff() {
        if (this.level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 0.1D, this.getZ(),
                    6, 0.2D, 0.05D, 0.2D, 0.02D);
        }
    }

    /** 몸을 낮추고(0.4초) → 대쉬로 돌진해서 베기 */
    static class DashStrikeGoal extends Goal {
        private static final int WINDUP_TICKS = 8;

        private final GoblinRogue mob;
        private int windup;

        DashStrikeGoal(GoblinRogue mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = mob.getTarget();
            if (target == null || !target.isAlive() || mob.dashCooldown > 0 || mob.fleeTicks > 0) {
                return false;
            }
            double dist = mob.distanceTo(target);
            return dist >= 3.5D && dist <= 9.0D && mob.hasLineOfSight(target)
                    && mob.getRandom().nextInt(6) == 0;
        }

        @Override
        public boolean canContinueToUse() {
            return this.windup > 0 && mob.getTarget() != null && mob.getTarget().isAlive();
        }

        @Override
        public void start() {
            this.windup = WINDUP_TICKS;
            mob.getNavigation().stop(); // 대쉬 직전 한 템포 멈춰서 노려봐요
        }

        @Override
        public void tick() {
            LivingEntity target = mob.getTarget();
            if (target == null) return;
            mob.getLookControl().setLookAt(target, 60.0F, 60.0F);
            this.windup--;
            if (this.windup <= 0) {
                mob.dash(target);
            }
        }

        @Override
        public void stop() {
            mob.dashCooldown = 50 + mob.getRandom().nextInt(50);
        }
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
