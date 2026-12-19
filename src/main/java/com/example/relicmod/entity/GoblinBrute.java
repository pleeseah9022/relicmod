package com.example.relicmod.entity;

import com.example.relicmod.combat.Shockwave;
import com.example.relicmod.registry.ModItems;
import com.example.relicmod.registry.ModSounds;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.object.PlayState;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/**
 * 오크 고블린: 느리지만 단단한 탱커.
 *  - 땅 내려치기(Shockwave): 지진 같은 화면 흔들림 + 먼지 물결 + 범위 피해 (지형은 부수지 않아요)
 *  - 내려친 직후 땅에서 큰 바위를 뽑아 머리 위로 들어 던짐
 *  - 플레이어가 멀리 떨어지면 바위로 견제
 */
public class GoblinBrute extends AbstractGoblin {
    private static final EntityDataAccessor<Integer> STATE =
            SynchedEntityData.defineId(GoblinBrute.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> BOULDER_STAGE =
            SynchedEntityData.defineId(GoblinBrute.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> BOULDER_START =
            SynchedEntityData.defineId(GoblinBrute.class, EntityDataSerializers.INT);

    private static final int STATE_NONE = 0;
    private static final int STATE_WINDUP = 1;   // 팔을 머리 위로 번쩍
    private static final int STATE_PICKUP = 2;   // 허리를 숙여 바위를 뽑는 중
    private static final int STATE_SLAM = 3;     // 내리찍는 순간 (연출용, 약 0.45초)
    private static final int STATE_THROW = 4;    // 바위를 던지는 순간 (연출용, 약 0.45초)

    private int slamCooldown = 100;
    private int rockCooldown = 60;
    private boolean rockPending;
    private int actionAnimTicks;   // 내리찍기/던지기 연출이 남은 시간

    public GoblinBrute(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 20;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 60.0)
                .add(Attributes.ATTACK_DAMAGE, 7.0)
                .add(Attributes.ATTACK_KNOCKBACK, 1.2)
                .add(Attributes.MOVEMENT_SPEED, 0.23)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.7)
                .add(Attributes.FOLLOW_RANGE, 28.0);
    }

    @Override
    protected PlayState chooseAnimation(AnimationState<AbstractGoblin> state) {
        if (this.getBoulderStage() == 1) return play(state, "pickup", HOLD);      // 땅에서 바위를 뽑는 중
        if (this.getBoulderStage() == 2) return play(state, "lift", HOLD);        // 바위를 머리 위로
        if (this.isSlamStriking()) return play(state, "slam", HOLD);              // 땅 내려치기
        if (this.isThrowing()) return play(state, "throw", HOLD);                 // 바위 던지기
        if (this.isWindingUp()) return play(state, "slam_windup", HOLD);          // 내려치기 예고
        return super.chooseAnimation(state);
    }

    @Override
    public int getArmStyle() {
        return 3;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(STATE, STATE_NONE);
        this.entityData.define(BOULDER_STAGE, 0);
        this.entityData.define(BOULDER_START, 0);
    }

    @Override
    public boolean isWindingUp() {
        return this.entityData.get(STATE) == STATE_WINDUP;
    }

    @Override
    public boolean isPickingUp() {
        return this.entityData.get(STATE) == STATE_PICKUP;
    }

    /** 내리찍는 연출 중인지 */
    public boolean isSlamStriking() {
        return this.entityData.get(STATE) == STATE_SLAM;
    }

    /** 바위를 던지는 연출 중인지 */
    public boolean isThrowing() {
        return this.entityData.get(STATE) == STATE_THROW;
    }

    private int slamImpactIn;   // 충격파가 터질 때까지 남은 틱 (주먹이 땅에 닿는 순간에 맞춰요)

    private void setState(int state) {
        this.entityData.set(STATE, state);
    }

    /** 0 없음 / 1 땅에서 솟아오르는 중 / 2 머리 위로 들어 올리는 중 */
    public int getBoulderStage() {
        return this.entityData.get(BOULDER_STAGE);
    }

    /** 현재 단계가 시작된 게임 시각 (클라이언트가 진행도를 계산할 때 사용) */
    public int getBoulderStart() {
        return this.entityData.get(BOULDER_START);
    }

    private void setBoulderStage(int stage) {
        this.entityData.set(BOULDER_STAGE, stage);
        this.entityData.set(BOULDER_START, (int) this.level().getGameTime());
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new GroundSlamGoal(this));
        this.goalSelector.addGoal(1, new BoulderThrowGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, false));
        this.goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 0.7));
        this.goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 8.0f));
        this.goalSelector.addGoal(5, new RandomLookAroundGoal(this));
        addPackTargets();
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.slamCooldown > 0) this.slamCooldown--;
        if (this.rockCooldown > 0) this.rockCooldown--;
        if (!this.level().isClientSide && this.slamImpactIn > 0 && --this.slamImpactIn == 0
                && this.level() instanceof ServerLevel impactLevel) {
            Shockwave.slam(impactLevel, this, 6.0F, e -> !(e instanceof AbstractGoblin));
        }
        if (!this.level().isClientSide && this.actionAnimTicks > 0 && --this.actionAnimTicks == 0) {
            int s = this.entityData.get(STATE);
            if (s == STATE_SLAM || s == STATE_THROW) {
                this.setState(STATE_NONE);
            }
        }
    }

    @Override protected SoundEvent voiceAmbient() { return ModSounds.BRUTE_AMBIENT.get(); }
    @Override protected SoundEvent voiceHurt() { return ModSounds.BRUTE_HURT.get(); }
    @Override protected SoundEvent voiceDeath() { return ModSounds.BRUTE_DEATH.get(); }
    @Override protected SoundEvent voiceAttack() { return ModSounds.BRUTE_ATTACK.get(); }
    @Override protected float voicePitch() { return 0.95F; }

    /** 땅 내려치기: 1.25초 예고 → 충격파. 끝나면 바위 던지기로 이어져요 */
    static class GroundSlamGoal extends Goal {
        private static final int WINDUP_TICKS = 25;
        private static final double TRIGGER_DIST_SQR = 36.0D; // 6칸

        private final GoblinBrute mob;
        private int windup;

        GroundSlamGoal(GoblinBrute mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = mob.getTarget();
            return target != null && target.isAlive()
                    && mob.slamCooldown <= 0
                    && mob.distanceToSqr(target) <= TRIGGER_DIST_SQR
                    && mob.hasLineOfSight(target);
        }

        @Override
        public boolean canContinueToUse() {
            LivingEntity target = mob.getTarget();
            return this.windup > 0 && target != null && target.isAlive();
        }

        @Override
        public void start() {
            this.windup = WINDUP_TICKS;
            mob.getNavigation().stop();
            mob.setState(STATE_WINDUP);
            mob.playSound(ModSounds.BRUTE_ROAR.get(), 1.2F, 1.0F);
        }

        @Override
        public void tick() {
            LivingEntity target = mob.getTarget();
            if (target != null) {
                mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
            }
            this.windup--;
            if (this.windup <= 0) {
                slam();
            }
        }

        @Override
        public void stop() {
            if (mob.actionAnimTicks <= 0) mob.setState(STATE_NONE);
            this.windup = 0;
        }

        private void slam() {
            mob.setState(STATE_SLAM);
            mob.actionAnimTicks = 10;
            mob.swing(InteractionHand.MAIN_HAND);   // 내리찍는 동작
            mob.slamCooldown = 160 + mob.getRandom().nextInt(60); // 8~11초마다
            mob.rockPending = true;                                // 이어서 바위 던지기

            mob.slamImpactIn = 3;   // 주먹이 땅에 닿는 약 0.15초 뒤에 충격파가 터져요
        }
    }

    /** 허리를 숙여 땅에서 바위를 뽑고(0.9초) → 머리 위로 들고(0.8초) → 던져요 */
    static class BoulderThrowGoal extends Goal {
        private static final int PICKUP_TICKS = 18;
        private static final int LIFT_TICKS = 16;
        private static final int PHASE_PICKUP = 1;
        private static final int PHASE_LIFT = 2;
        private static final int PHASE_DONE = 3;

        private final GoblinBrute mob;
        private int phase;
        private int timer;

        BoulderThrowGoal(GoblinBrute mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = mob.getTarget();
            if (target == null || !target.isAlive()) {
                mob.rockPending = false;
                return false;
            }
            if (mob.actionAnimTicks > 0) return false; // 내리찍는 연출이 끝난 뒤에 바위를 뽑아요
            if (mob.rockPending) {
                if (!mob.hasLineOfSight(target)) {
                    mob.rockPending = false;
                    return false;
                }
                return true; // 땅 내려치기 직후 연계
            }
            double dist = mob.distanceTo(target);
            return mob.rockCooldown <= 0 && dist >= 8.0D && dist <= 18.0D
                    && mob.hasLineOfSight(target) && mob.getRandom().nextInt(15) == 0;
        }

        @Override
        public boolean canContinueToUse() {
            LivingEntity target = mob.getTarget();
            return this.phase != PHASE_DONE && target != null && target.isAlive();
        }

        @Override
        public void start() {
            this.phase = PHASE_PICKUP;
            this.timer = PICKUP_TICKS;
            mob.getNavigation().stop();
            mob.setState(STATE_PICKUP);
            mob.setBoulderStage(1);
            burst();
            mob.playSound(SoundEvents.GRAVEL_BREAK, 1.2F, 0.5F);
        }

        @Override
        public void tick() {
            LivingEntity target = mob.getTarget();
            if (target != null) {
                mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
            }
            this.timer--;
            if (this.phase == PHASE_PICKUP) {
                if (this.timer % 4 == 0) burst(); // 바위가 솟아오르는 동안 땅이 부스러져요
                if (this.timer <= 0) {
                    this.phase = PHASE_LIFT;
                    this.timer = LIFT_TICKS;
                    mob.setState(STATE_WINDUP);
                    mob.setBoulderStage(2);
                    mob.playSound(SoundEvents.STONE_BREAK, 1.2F, 0.5F);
                }
            } else if (this.phase == PHASE_LIFT && this.timer <= 0) {
                throwBoulder();
                this.phase = PHASE_DONE;
            }
        }

        @Override
        public void stop() {
            if (mob.actionAnimTicks <= 0) mob.setState(STATE_NONE);
            mob.setBoulderStage(0);
            mob.rockPending = false;
            mob.rockCooldown = 100 + mob.getRandom().nextInt(60);
            this.phase = 0;
        }

        private void burst() {
            if (!(mob.level() instanceof ServerLevel server)) return;
            Vec3 front = Vec3.directionFromRotation(0.0F, mob.getYRot()).scale(1.4D);
            BlockState state = mob.level().getBlockState(mob.blockPosition().below());
            if (state.isAir()) {
                state = Blocks.DIRT.defaultBlockState();
            }
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                    mob.getX() + front.x, mob.getY() + 0.1D, mob.getZ() + front.z,
                    12, 0.4D, 0.1D, 0.4D, 0.1D);
        }

        private void throwBoulder() {
            LivingEntity target = mob.getTarget();
            if (target == null) return;
            Level level = mob.level();
            ThrownBoulder boulder = new ThrownBoulder(level, mob);
            boulder.setPos(mob.getX(), mob.getY() + mob.getBbHeight() + 0.2D, mob.getZ());
            double dx = target.getX() - boulder.getX();
            double dy = target.getY(0.5D) - boulder.getY();
            double dz = target.getZ() - boulder.getZ();
            double horizontal = Math.sqrt(dx * dx + dz * dz);
            boulder.shoot(dx, dy + horizontal * 0.1D, dz, 1.15F, 3.0F);
            mob.setState(STATE_THROW);
            mob.actionAnimTicks = 9;
            mob.swing(InteractionHand.MAIN_HAND);
            level.playSound(null, mob.blockPosition(), SoundEvents.SNOWBALL_THROW,
                    SoundSource.HOSTILE, 1.2F, 0.4F);
            level.addFreshEntity(boulder);
        }
    }
}
