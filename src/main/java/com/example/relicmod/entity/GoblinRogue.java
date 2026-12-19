package com.example.relicmod.entity;

import com.example.relicmod.ai.CircleStrafeGoal;
import com.example.relicmod.registry.ModItems;
import com.example.relicmod.registry.ModSounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * 단검 고블린: 날렵하게 움직이는 근접 몹. 대쉬는 공격과 묶인 연출이 아니라 '이동 기술'이에요.
 *  - 대쉬는 상황을 보고 스스로 골라서 써요 (안 쓰기도 해요)
 *      · 거리가 멀면 파고들기 / 가까우면 옆으로 피하기 / 위험하면(체력이 낮으면) 거리 벌리기
 *  - 대쉬 직후 공격하는 건 정해진 순서가 아니에요. 가까워지면 평소처럼 근접 공격을 해요
 *  - 도망(걸어서 멀어지기)은 가끔, 체력이 낮을 때 더 자주 해요
 */
public class GoblinRogue extends AbstractGoblin {
    private int fleeTicks;
    private int dashCooldown = 40;
    private int strikeTicks;   // 파고들어 공격하는 시간 (이때는 맴돌지 않고 곧장 때려요)
    private int stalkTicks;    // 빈틈을 노리며 맴도는 시간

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
        this.goalSelector.addGoal(2, new AutonomousDashGoal(this));
        this.goalSelector.addGoal(3, new CircleStrafeGoal(this, 1.3D, 3.0D, 9.0D) {
            @Override
            public boolean canUse() {
                return GoblinRogue.this.stalkTicks > 0 && super.canUse();   // 노리는 시간에만 맴돌아요
            }
        });
        this.goalSelector.addGoal(4, new MeleeAttackGoal(this, 1.35, false));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.9));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0f));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        addPackTargets();
    }

    @Override
    protected PlayState chooseAnimation(AnimationState<AbstractGoblin> state) {
        if (this.attackAnimTicks <= 0 && this.getDeltaMovement().horizontalDistance() > 0.55D) return play(state, "dash", LOOP); // 대쉬 중
        return super.chooseAnimation(state);
    }

    @Override
    public int getArmStyle() {
        return 2;
    }

    @Override protected SoundEvent voiceAmbient() { return ModSounds.ROGUE_AMBIENT.get(); }
    @Override protected SoundEvent voiceHurt() { return ModSounds.ROGUE_HURT.get(); }
    @Override protected SoundEvent voiceDeath() { return ModSounds.ROGUE_DEATH.get(); }
    @Override protected SoundEvent voiceAttack() { return ModSounds.ROGUE_ATTACK.get(); }
    @Override protected float voicePitch() { return 1.1F; }

    @Override
    protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.GOBLIN_DAGGER.get()));
    }

    @Override
    public void aiStep() {
        if (this.dashCooldown > 0) this.dashCooldown--;
        if (this.strikeTicks > 0) this.strikeTicks--;
        if (this.stalkTicks > 0) this.stalkTicks--;
        if (this.getTarget() != null && this.strikeTicks <= 0 && this.stalkTicks <= 0) {
            // 65%는 곧장 파고들어 때리고, 35%는 잠깐 맴돌며 노려요
            if (this.random.nextFloat() < 0.65F) this.strikeTicks = 50 + this.random.nextInt(50);
            else this.stalkTicks = 30 + this.random.nextInt(30);
        }

        // 가끔 싸우다 말고 슬쩍 물러나요
        LivingEntity target = this.getTarget();
        if (target != null && this.fleeTicks <= 0 && this.distanceToSqr(target) < 16.0D
                && this.random.nextInt(320) == 0) {
            this.fleeTicks = 10 + this.random.nextInt(15);
        }
        super.aiStep();
    }

    // 공격이 맞아도 대쉬/도망은 정해지지 않아요. 체력이 낮으면 도망칠 확률이 높아요.
    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit) {
            if (this.isLowHealth()) {
                this.fleeTicks = 40 + this.random.nextInt(40);
            } else if (this.random.nextFloat() < 0.08F) {
                this.fleeTicks = 15 + this.random.nextInt(25);
            }
        }
        return hit;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean result = super.hurt(source, amount);
        if (result && source.getEntity() instanceof Player
                && this.random.nextFloat() < (this.isLowHealth() ? 0.7F : 0.1F)) {
            this.fleeTicks = Math.max(this.fleeTicks, 20 + this.random.nextInt(30));
        }
        return result;
    }

    private LivingEntity getThreat() {
        return this.getTarget() != null ? this.getTarget() : this.getLastHurtByMob();
    }

    /** 대쉬: 짧게 솟구치며 지정한 방향(수평)으로 쭉 (약 4~5칸) */
    private void dash(Vec3 dir, double power) {
        Vec3 flat = new Vec3(dir.x, 0.0D, dir.z);
        if (flat.lengthSqr() < 1.0E-4D) return;
        flat = flat.normalize();
        this.setDeltaMovement(flat.x * power, 0.2D, flat.z * power);
        this.hasImpulse = true;
        this.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.9F, 1.5F);
        if (this.level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 0.1D, this.getZ(),
                    6, 0.2D, 0.05D, 0.2D, 0.02D);
        }
    }

    /** 상황에 맞는 대쉬를 스스로 고르는 AI. 이동/시선을 점유하지 않아 다른 행동과 함께 돌아가요 */
    static class AutonomousDashGoal extends Goal {
        private final GoblinRogue mob;

        AutonomousDashGoal(GoblinRogue mob) {
            this.mob = mob;
            this.setFlags(EnumSet.noneOf(Goal.Flag.class));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = mob.getTarget();
            if (target == null || !target.isAlive() || mob.dashCooldown > 0 || mob.isInWater()) {
                return false;
            }
            double dist = mob.distanceTo(target);
            // 매 판단마다 1/10 확률로만 시도해요 → 대쉬를 쓰지 않고 지나가는 때도 많아요
            return dist >= 1.5D && dist <= 10.0D && mob.getRandom().nextInt(18) == 0;
        }

        @Override
        public boolean canContinueToUse() {
            return false;
        }

        @Override
        public void start() {
            LivingEntity target = mob.getTarget();
            if (target == null) return;

            double dist = mob.distanceTo(target);
            boolean low = mob.isLowHealth();
            Vec3 toTarget = target.position().subtract(mob.position());
            toTarget = new Vec3(toTarget.x, 0.0D, toTarget.z);
            if (toTarget.lengthSqr() < 1.0E-4D) return;
            Vec3 forward = toTarget.normalize();
            Vec3 side = new Vec3(-forward.z, 0.0D, forward.x);

            // 상황별 가중치로 대쉬 종류 선택
            boolean striking = mob.strikeTicks > 0;
            double wToward = low ? 0.0D : Mth_clamp(dist - 3.0D, 0.0D, 6.0D) * (striking ? 2.0D : 1.0D);   // 멀수록 파고들기
            double wSide = (!striking && dist >= 2.0D && dist <= 9.0D) ? 2.0D : 0.0D;                       // 노릴 때만 옆으로 돌기
            double wAway = (!striking && dist < 3.0D ? 1.0D : 0.0D) + (low ? 6.0D : 0.0D);                  // 위험할 때만 빠지기
            double total = wToward + wSide + wAway;
            if (total <= 0.0D) return;

            double roll = mob.getRandom().nextDouble() * total;
            if (roll < wToward) {
                mob.dash(forward, 0.95D);
                mob.strikeTicks = Math.max(mob.strikeTicks, 40);   // 파고든 뒤에는 곧장 공격해요
            } else if (roll < wToward + wSide) {
                double sign = mob.getRandom().nextBoolean() ? 1.0D : -1.0D;
                // 옆으로 + 살짝 앞쪽으로 빗겨 들어가 원을 그리듯이
                mob.dash(side.scale(sign).add(forward.scale(0.3D)), 0.8D);
            } else {
                Vec3 away = forward.scale(-1.0D);
                double rot = (mob.getRandom().nextDouble() - 0.5D) * 0.9D;
                mob.dash(new Vec3(away.x * Math.cos(rot) - away.z * Math.sin(rot), 0.0D,
                        away.x * Math.sin(rot) + away.z * Math.cos(rot)), 0.95D);
            }
            mob.dashCooldown = 70 + mob.getRandom().nextInt(90); // 3.5~8초 간격
        }

        private static double Mth_clamp(double v, double lo, double hi) {
            return Math.max(lo, Math.min(hi, v));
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
