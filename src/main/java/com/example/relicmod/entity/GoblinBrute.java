package com.example.relicmod.entity;

import com.example.relicmod.ShakeState;
import com.example.relicmod.registry.ModItems;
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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/**
 * 오크 고블린: 느리지만 단단한 탱커.
 *  - 땅 내려치기: 예고 → 충격파 + 화면 흔들림
 *  - 내려친 직후 땅의 돌을 집어 들어 플레이어에게 던짐
 *  - 멀리서 거리를 벌리면 돌을 집어 던져 견제
 */
public class GoblinBrute extends AbstractGoblin {
    private static final EntityDataAccessor<Integer> STATE =
            SynchedEntityData.defineId(GoblinBrute.class, EntityDataSerializers.INT);
    private static final int STATE_NONE = 0;
    private static final int STATE_WINDUP = 1;   // 팔을 머리 위로 번쩍
    private static final int STATE_PICKUP = 2;   // 허리를 숙여 돌을 줍는 중

    private static final byte EVENT_SLAM = 120;  // 클라이언트에 '화면 흔들림' 신호

    private int slamCooldown = 100;
    private int rockCooldown = 60;
    private boolean rockPending;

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
    public int getArmStyle() {
        return 3;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(STATE, STATE_NONE);
    }

    @Override
    public boolean isWindingUp() {
        return this.entityData.get(STATE) == STATE_WINDUP;
    }

    @Override
    public boolean isPickingUp() {
        return this.entityData.get(STATE) == STATE_PICKUP;
    }

    private void setState(int state) {
        this.entityData.set(STATE, state);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new GroundSlamGoal(this));
        this.goalSelector.addGoal(1, new RockThrowGoal(this));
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
    }

    @Override
    protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.GOBLIN_CLUB.get()));
    }

    // 클라이언트: 화면 흔들림 시작
    @Override
    public void handleEntityEvent(byte id) {
        if (id == EVENT_SLAM) {
            ShakeState.start(this.position(), 14);
        } else {
            super.handleEntityEvent(id);
        }
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return SoundEvents.VINDICATOR_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.VINDICATOR_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.VINDICATOR_DEATH;
    }

    /** 땅 내려치기: 1.25초 예고 → 충격파. 끝나면 돌 던지기로 이어져요 */
    static class GroundSlamGoal extends Goal {
        private static final int WINDUP_TICKS = 25;
        private static final double TRIGGER_DIST_SQR = 36.0D; // 6칸
        private static final double SLAM_RADIUS = 5.0D;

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
            mob.playSound(SoundEvents.RAVAGER_ROAR, 1.0F, 0.7F);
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
            mob.setState(STATE_NONE);
            this.windup = 0;
        }

        private void slam() {
            Level level = mob.level();
            mob.setState(STATE_NONE);
            mob.swing(InteractionHand.MAIN_HAND);
            mob.slamCooldown = 160 + mob.getRandom().nextInt(60); // 8~11초마다
            mob.rockPending = true; // 내려친 뒤 돌을 집어 던질 차례

            level.playSound(null, mob.blockPosition(), SoundEvents.GENERIC_EXPLODE,
                    SoundSource.HOSTILE, 1.2F, 0.6F);
            level.playSound(null, mob.blockPosition(), SoundEvents.ANVIL_LAND,
                    SoundSource.HOSTILE, 1.0F, 0.5F);

            if (level instanceof ServerLevel server) {
                BlockState state = level.getBlockState(mob.blockPosition().below());
                if (state.isAir()) {
                    state = Blocks.DIRT.defaultBlockState();
                }
                for (double radius : new double[]{1.5D, 3.0D, 4.5D}) {
                    for (int i = 0; i < 16; i++) {
                        double angle = i * Math.PI / 8.0D;
                        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                                mob.getX() + Math.cos(angle) * radius,
                                mob.getY() + 0.1D,
                                mob.getZ() + Math.sin(angle) * radius,
                                3, 0.15D, 0.1D, 0.15D, 0.08D);
                    }
                }

                AABB box = mob.getBoundingBox().inflate(SLAM_RADIUS, 1.5D, SLAM_RADIUS);
                for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box,
                        e -> e != mob && !(e instanceof AbstractGoblin))) {
                    if (victim.distanceTo(mob) > SLAM_RADIUS) continue;
                    if (victim.getY() > mob.getY() + 1.0D) continue; // 점프 회피
                    victim.hurt(level.damageSources().mobAttack(mob), 6.0F);
                    Vec3 push = victim.position().subtract(mob.position());
                    push = new Vec3(push.x, 0.0D, push.z);
                    if (push.lengthSqr() > 1.0E-4D) {
                        push = push.normalize().scale(0.6D);
                    }
                    victim.push(push.x, 0.55D, push.z);
                    victim.hurtMarked = true;
                }

                level.broadcastEntityEvent(mob, EVENT_SLAM);
            }
        }
    }

    /** 허리를 숙여 돌을 줍고(0.9초) → 머리 위로 들고(0.8초) → 던져요 */
    static class RockThrowGoal extends Goal {
        private static final int PICKUP_TICKS = 18;
        private static final int LIFT_TICKS = 16;
        private static final int PHASE_PICKUP = 1;
        private static final int PHASE_LIFT = 2;
        private static final int PHASE_DONE = 3;

        private final GoblinBrute mob;
        private int phase;
        private int timer;

        RockThrowGoal(GoblinBrute mob) {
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
            if (mob.rockPending) {
                if (!mob.hasLineOfSight(target)) {
                    mob.rockPending = false;
                    return false;
                }
                return true; // 땅 내려치기 직후 연계
            }
            // 단독 사용: 플레이어가 거리를 벌리면 돌을 던져 견제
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
            mob.playSound(SoundEvents.GRAVEL_BREAK, 1.0F, 0.6F);
        }

        @Override
        public void tick() {
            LivingEntity target = mob.getTarget();
            if (target != null) {
                mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
            }
            this.timer--;
            if (this.phase == PHASE_PICKUP && this.timer <= 0) {
                // 돌을 쥐고 번쩍 들어올림 (보조 손에 돌이 보여요)
                this.phase = PHASE_LIFT;
                this.timer = LIFT_TICKS;
                mob.setState(STATE_WINDUP);
                mob.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.COBBLESTONE));
                mob.setDropChance(EquipmentSlot.OFFHAND, 0.0F);
                mob.playSound(SoundEvents.STONE_BREAK, 1.0F, 0.7F);
            } else if (this.phase == PHASE_LIFT && this.timer <= 0) {
                throwRock();
                this.phase = PHASE_DONE;
            }
        }

        @Override
        public void stop() {
            mob.setState(STATE_NONE);
            mob.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            mob.rockPending = false;
            mob.rockCooldown = 100 + mob.getRandom().nextInt(60);
            this.phase = 0;
        }

        private void throwRock() {
            LivingEntity target = mob.getTarget();
            if (target == null) return;
            Level level = mob.level();
            ThrownRock rock = new ThrownRock(level, mob);
            double dx = target.getX() - mob.getX();
            double dy = target.getEyeY() - rock.getY();
            double dz = target.getZ() - mob.getZ();
            double horizontal = Math.sqrt(dx * dx + dz * dz);
            rock.shoot(dx, dy + horizontal * 0.12D, dz, 1.4F, 4.0F);
            mob.swing(InteractionHand.MAIN_HAND);
            level.playSound(null, mob.blockPosition(), SoundEvents.SNOWBALL_THROW,
                    SoundSource.HOSTILE, 1.0F, 0.5F);
            level.addFreshEntity(rock);
        }
    }
}
