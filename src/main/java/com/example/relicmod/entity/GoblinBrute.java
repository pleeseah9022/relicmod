package com.example.relicmod.entity;

import com.example.relicmod.ShakeState;
import com.example.relicmod.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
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
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

/**
 * 오크 고블린: 느리지만 단단한 탱커.
 *  - 땅 내려치기: 예고 → 충격파. 화면이 흔들리고 주변 지면의 블록이 실제로 물결처럼 튀어 올라요
 *  - 내려친 직후 땅에서 큰 바위를 솟아오르게 해 머리 위로 들어 올려 던져요
 *  - 플레이어가 멀리 떨어지면 바위로 견제해요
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

    private static final byte EVENT_SLAM = 120;  // 클라이언트에 '화면 흔들림' 신호

    private int slamCooldown = 100;
    private int rockCooldown = 60;
    private boolean rockPending;

    // 지면 파동 (내려친 자리에서 바깥으로 퍼지는 블록 물결)
    private int waveTick = -1;
    private BlockPos waveOrigin = BlockPos.ZERO;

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
        if (this.waveTick >= 0 && !this.level().isClientSide) {
            tickShockwave();
        }
    }

    // ---------------- 지면 파동 ----------------

    /** 2틱마다 한 겹씩 바깥으로 퍼지는 물결 (반경 1→4칸) */
    private void tickShockwave() {
        if (this.waveTick % 2 == 0) {
            int ring = this.waveTick / 2 + 1;
            if (ring <= 4) {
                launchRing(ring);
            }
        }
        this.waveTick++;
        if (this.waveTick > 10) {
            this.waveTick = -1;
        }
    }

    private void launchRing(int radius) {
        Level level = this.level();
        // 몹 griefing 규칙이 꺼져 있으면 지형은 건드리지 않아요
        if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) return;

        Set<BlockPos> done = new HashSet<>();
        int count = radius * 6;
        for (int i = 0; i < count; i++) {
            double angle = 2.0D * Math.PI * i / count;
            int x = this.waveOrigin.getX() + (int) Math.round(Math.cos(angle) * radius);
            int z = this.waveOrigin.getZ() + (int) Math.round(Math.sin(angle) * radius);
            BlockPos ground = findGround(level, x, this.waveOrigin.getY() - 1, z);
            if (ground == null || !done.add(ground)) continue;

            // 위에 누가 서 있으면 건너뛰어요 (블록이 다시 내려앉으며 끼는 일을 막아요)
            AABB above = new AABB(ground.above()).inflate(0.1D, 0.5D, 0.1D);
            if (!level.getEntitiesOfClass(LivingEntity.class, above).isEmpty()) continue;

            BlockState state = level.getBlockState(ground);
            FallingBlockEntity block = FallingBlockEntity.fall(level, ground, state);
            block.dropItem = false;
            block.setDeltaMovement(0.0D,
                    0.28D - radius * 0.03D + this.getRandom().nextDouble() * 0.08D, 0.0D);
            block.hurtMarked = true;
        }
    }

    private static BlockPos findGround(Level level, int x, int baseY, int z) {
        for (int dy = 1; dy >= -2; dy--) {
            BlockPos pos = new BlockPos(x, baseY + dy, z);
            if (canLaunch(level, pos)) return pos;
        }
        return null;
    }

    /** 튀어 오를 수 있는 '지표면의 단단한 일반 블록'인지 */
    private static boolean canLaunch(Level level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (s.isAir() || s.hasBlockEntity() || s.getBlock() instanceof FallingBlock
                || s.is(BlockTags.LEAVES)) {
            return false;
        }
        if (s.getDestroySpeed(level, pos) < 0 || !s.isCollisionShapeFullBlock(level, pos)) {
            return false;
        }
        return level.getBlockState(pos.above()).isAir();
    }

    // ---------------- 기타 ----------------

    @Override
    protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.GOBLIN_CLUB.get()));
    }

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

    // ---------------- AI ----------------

    /** 땅 내려치기: 1.25초 예고 → 충격파 + 지면 파동. 끝나면 바위 던지기로 이어져요 */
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
            mob.rockPending = true;                                // 이어서 바위 던지기
            mob.waveTick = 0;                                      // 지면 파동 시작
            mob.waveOrigin = mob.blockPosition();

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
            burst(1.1D);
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
                // 바위가 솟아오르는 동안 땅이 부스러져요
                if (this.timer % 4 == 0) burst(1.1D);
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
            mob.setState(STATE_NONE);
            mob.setBoulderStage(0);
            mob.rockPending = false;
            mob.rockCooldown = 100 + mob.getRandom().nextInt(60);
            this.phase = 0;
        }

        /** 오크 앞 땅에서 흙먼지/돌가루가 튀는 효과 */
        private void burst(double frontDistance) {
            if (!(mob.level() instanceof ServerLevel server)) return;
            Vec3 front = Vec3.directionFromRotation(0.0F, mob.getYRot()).scale(frontDistance * 1.3D);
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
            // 머리 위에서 던지기 시작해요
            boulder.setPos(mob.getX(), mob.getY() + mob.getBbHeight() + 0.2D, mob.getZ());
            double dx = target.getX() - boulder.getX();
            double dy = target.getY(0.5D) - boulder.getY();
            double dz = target.getZ() - boulder.getZ();
            double horizontal = Math.sqrt(dx * dx + dz * dz);
            boulder.shoot(dx, dy + horizontal * 0.1D, dz, 1.15F, 3.0F);
            mob.swing(InteractionHand.MAIN_HAND);
            level.playSound(null, mob.blockPosition(), SoundEvents.SNOWBALL_THROW,
                    SoundSource.HOSTILE, 1.2F, 0.4F);
            level.addFreshEntity(boulder);
        }
    }
}
