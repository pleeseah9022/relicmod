package com.example.relicmod.entity;

import com.example.relicmod.combat.Binding;
import com.example.relicmod.combat.Summoning;
import com.example.relicmod.registry.ModEffects;
import com.example.relicmod.registry.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.level.ServerLevelAccessor;
import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import com.example.relicmod.registry.ModItems;
import com.example.relicmod.registry.ModSounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

/**
 * 고블린 주술사: 부대 뒤에서 마법으로 지원하는 약한 마법사 (우선 처치 대상)
 *  - 투지 주문: 주변 고블린에게 속도+힘 (12초) + 약간 회복, 마력의 연결선이 보여요
 *  - 저주 구체: 느린 구체, 맞으면 구속/나약함/실명 중 하나
 *  - 속박: 대상 발밑에 초록 마법진을 그려요. 마지막 0.5초에 위치가 고정되고, 그때 안에 있으면 덩굴에 묶여 2.5초간 꼼짝 못 해요
 *  - 방어: 플레이어가 바짝 붙으면 충격파로 밀어내고 연기와 함께 순간이동
 * 주문은 한 번에 하나만, 사이에 쉬는 시간이 있어요.
 * 주술사는 언제 어떻게 나타나든 항상 고블린 호위 무리(3~5마리)와 함께 나타나고, 그들이 따라다녀요.
 */
public class GoblinShaman extends AbstractGoblin {
    private static final EntityDataAccessor<Integer> CAST =
            SynchedEntityData.defineId(GoblinShaman.class, EntityDataSerializers.INT);

    private static final int NONE = 0;
    private static final int RALLY = 1;
    private static final int CURSE = 2;
    private static final int BIND = 3;
    private static final double BIND_RADIUS = 2.4D;
    private static final int WARD = 4;

    private int globalCooldown = 60;
    private int rallyCooldown = 60;
    private int curseCooldown = 40;
    private int bindCooldown = 160;
    private Vec3 bindSpot = Vec3.ZERO;   // 속박 마법진 위치
    private int wardCooldown = 0;

    public GoblinShaman(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 12;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.ATTACK_DAMAGE, 2.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 28.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(CAST, NONE);
    }

    private void setCast(int cast) {
        this.entityData.set(CAST, cast);
    }

    @Override
    public int getCastType() {
        return this.entityData.get(CAST);
    }

    @Override
    public boolean isWindingUp() {
        return this.getCastType() == RALLY;   // 두 팔을 번쩍
    }

    @Override
    public boolean isPickingUp() {
        return this.getCastType() == BIND;    // 몸을 숙여 지팡이로 땅을 두드림
    }

    @Override
    protected PlayState chooseAnimation(AnimationState<AbstractGoblin> state) {
        switch (this.getCastType()) {   // 주문마다 지팡이로 땅을 찍는 방식이 달라요
            case RALLY: return play(state, "cast_rally", HOLD);
            case CURSE: return play(state, "cast_curse", HOLD);
            case BIND: return play(state, "cast_bind", HOLD);
            case WARD: return play(state, "cast_ward", HOLD);
            default: return super.chooseAnimation(state);
        }
    }

    @Override
    public int getArmStyle() {
        return 4;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new SpellGoal(this));
        this.goalSelector.addGoal(2, new CloseBashGoal(this));
        this.goalSelector.addGoal(3, new StayBehindGoal(this));
        this.goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.8));
        this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8.0f));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        addPackTargets();
    }

    @Override protected SoundEvent voiceAmbient() { return ModSounds.SHAMAN_AMBIENT.get(); }
    @Override protected SoundEvent voiceHurt() { return ModSounds.SHAMAN_HURT.get(); }
    @Override protected SoundEvent voiceDeath() { return ModSounds.SHAMAN_DEATH.get(); }
    @Override protected float voicePitch() { return 1.05F; }

    @Override
    protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.GOBLIN_STAFF.get()));
    }

    @Override
    public void aiStep() {
        if (this.globalCooldown > 0) this.globalCooldown--;
        if (this.rallyCooldown > 0) this.rallyCooldown--;
        if (this.curseCooldown > 0) this.curseCooldown--;
        if (this.bindCooldown > 0) this.bindCooldown--;
        if (this.wardCooldown > 0) this.wardCooldown--;
        super.aiStep();
    }

    // ---------------- 호위 무리 ----------------

    /** 스폰 방식(자연/알/명령)과 상관없이 항상 고블린 호위와 함께 나타나요 */
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                        @Nullable SpawnGroupData data, @Nullable CompoundTag tag) {
        data = super.finalizeSpawn(level, difficulty, reason, data, tag);
        if (reason != MobSpawnType.MOB_SUMMONED) {
            spawnEscort(level, difficulty, reason);
        }
        return data;
    }

    private void spawnEscort(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason) {
        List<EntityType<? extends AbstractGoblin>> party = new ArrayList<>();
        int clubs = 2 + this.random.nextInt(2);                        // 방망이 고블린 2~3
        for (int i = 0; i < clubs; i++) party.add(ModEntities.GOBLIN.get());
        party.add(ModEntities.GOBLIN_SPEAR_THROWER.get());             // 투창 1
        if (this.random.nextBoolean()) party.add(ModEntities.GOBLIN_ROGUE.get());   // 단검 0~1
        for (EntityType<? extends AbstractGoblin> type : party) {
            for (int attempt = 0; attempt < 8; attempt++) {
                AbstractGoblin escort = type.create(level.getLevel());
                if (escort == null) break;
                double angle = this.random.nextDouble() * Math.PI * 2.0D;
                double radius = 1.5D + this.random.nextDouble() * 2.0D;
                escort.moveTo(this.getX() + Math.cos(angle) * radius, this.getY(), this.getZ() + Math.sin(angle) * radius,
                        this.random.nextFloat() * 360.0F, 0.0F);
                if (!level.noCollision(escort)) {
                    escort.discard();
                    continue;
                }
                escort.finalizeSpawn(level, difficulty, reason, null, null);
                escort.setLeader(this.getUUID());
                level.addFreshEntity(escort);
                break;
            }
        }
    }

    // ---------------- 주문 ----------------

    /** 주변의 적대 고블린 동료들 (주술사 자신 제외) */
    private List<AbstractGoblin> allies(double range) {
        AABB box = this.getBoundingBox().inflate(range);
        return this.level().getEntitiesOfClass(AbstractGoblin.class, box,
                g -> g != this && g.isAlive() && !g.isAllied() && !(g instanceof GoblinShaman));
    }

    private void rally() {
        if (!(this.level() instanceof ServerLevel server)) return;
        for (AbstractGoblin ally : allies(14.0D)) {
            ally.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 240, 0));
            ally.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 240, 0));
            ally.heal(3.0F);
            Summoning.beam(server, this.position(), ally.position());
        }
        server.sendParticles(ParticleTypes.WITCH, this.getX(), this.getY() + 1.0D, this.getZ(),
                20, 0.5D, 0.6D, 0.5D, 0.1D);
        this.playSound(SoundEvents.EVOKER_CAST_SPELL, 1.0F, 1.0F);
        this.rallyCooldown = 300; // 15초
    }

    private void curse() {
        LivingEntity target = this.getTarget();
        if (target == null) return;
        CurseBolt bolt = new CurseBolt(this.level(), this);
        double dx = target.getX() - this.getX();
        double dy = target.getY(0.5D) - bolt.getY();
        double dz = target.getZ() - this.getZ();
        bolt.shoot(dx, dy, dz, 0.75F, 2.0F);
        this.swing(InteractionHand.MAIN_HAND);
        this.playSound(SoundEvents.ILLUSIONER_CAST_SPELL, 1.0F, 1.2F);
        this.level().addFreshEntity(bolt);
        this.curseCooldown = 80 + this.random.nextInt(40);
    }

    /** 속박: 마법진 안에 있던 대상(고블린 제외)을 덩굴로 묶어요 */
    private void bind() {
        if (!(this.level() instanceof ServerLevel server)) return;
        Binding.bindArea(server, this.bindSpot, BIND_RADIUS, e -> e != this && !(e instanceof AbstractGoblin), 50);
        this.playSound(SoundEvents.EVOKER_FANGS_ATTACK, 1.0F, 0.8F);
        this.playSound(SoundEvents.GRASS_BREAK, 1.0F, 0.7F);
        this.bindCooldown = 400 + this.random.nextInt(200);   // 20~30초
    }

    /** 방어: 가까이 붙은 대상을 충격파로 밀어내고 연기와 함께 순간이동 */
    private void ward() {
        if (!(this.level() instanceof ServerLevel server)) return;
        AABB box = this.getBoundingBox().inflate(4.0D);
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != this && !(e instanceof AbstractGoblin))) {
            Vec3 push = victim.position().subtract(this.position());
            push = new Vec3(push.x, 0.0D, push.z);
            if (push.lengthSqr() > 1.0E-4D) {
                push = push.normalize().scale(1.1D);
            }
            victim.hurt(server.damageSources().indirectMagic(this, this), 2.0F);
            victim.push(push.x, 0.45D, push.z);
            victim.hurtMarked = true;
        }
        server.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 0.6D, this.getZ(),
                25, 0.5D, 0.5D, 0.5D, 0.08D);
        LivingEntity target = this.getTarget();
        if (target != null) {
            Vec3 spot = DefaultRandomPos.getPosAway(this, 9, 4, target.position());
            if (spot != null && this.randomTeleport(spot.x, spot.y, spot.z, true)) {
                server.sendParticles(ParticleTypes.WITCH, this.getX(), this.getY() + 0.6D, this.getZ(),
                        20, 0.4D, 0.5D, 0.4D, 0.1D);
                this.playSound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.0F, 1.0F);
            }
        }
        this.wardCooldown = 160;
    }

    // ---------------- AI ----------------

    /** 상황을 보고 주문을 하나 골라 시전 (예고 동작 → 발동) */
    static class SpellGoal extends Goal {
        private final GoblinShaman mob;
        private int spell;
        private int timer;
        private int total;   // 시전 전체 길이 (기 모으는 진행도 계산용)

        SpellGoal(GoblinShaman mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = mob.getTarget();
            if (target == null || !target.isAlive() || mob.globalCooldown > 0) return false;
            this.spell = choose(target);
            return this.spell != NONE;
        }

        private int choose(LivingEntity target) {
            double dist = mob.distanceTo(target);
            RandomSource r = mob.getRandom();
            if (dist < 3.5D && mob.wardCooldown <= 0) return WARD;
            if (mob.rallyCooldown <= 0 && r.nextInt(3) == 0) {
                for (AbstractGoblin g : mob.allies(14.0D)) {
                    if (!g.hasEffect(MobEffects.DAMAGE_BOOST)) return RALLY; // 버프가 필요한 동료가 있을 때만
                }
            }
            if (mob.bindCooldown <= 0 && dist >= 4.0D && dist <= 18.0D && mob.hasLineOfSight(target)
                    && !target.hasEffect(ModEffects.BINDING.get()) && r.nextInt(3) == 0) return BIND;
            if (mob.curseCooldown <= 0 && dist >= 4.0D && dist <= 16.0D
                    && mob.hasLineOfSight(target) && r.nextInt(3) == 0) return CURSE;
            return NONE;
        }

        @Override
        public boolean canContinueToUse() {
            LivingEntity target = mob.getTarget();
            return this.timer > 0 && target != null && target.isAlive();
        }

        @Override
        public void start() {
            this.timer = switch (this.spell) {   // 0.5초 기 모으기 + 주문 동작 (애니메이션 길이와 같아요)
                case RALLY -> 34;
                case CURSE -> 26;
                case BIND -> 42;
                default -> 22;
            };
            this.total = this.timer;
            mob.setCast(this.spell);
            LivingEntity first = mob.getTarget();
            if (this.spell == BIND && first != null) mob.bindSpot = first.position();
            mob.getNavigation().stop();
            mob.playSound(chargeSound(this.spell), 1.1F, 1.0F);   // 기 모으는 소리
        }

        private static net.minecraft.sounds.SoundEvent chargeSound(int spell) {
            return switch (spell) {
                case RALLY -> ModSounds.SHAMAN_CHARGE.get();
                case BIND -> ModSounds.SHAMAN_CHARGE_LONG.get();
                default -> ModSounds.SHAMAN_CHARGE_QUICK.get();
            };
        }

        @Override
        public void tick() {
            LivingEntity target = mob.getTarget();
            if (target != null) {
                mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
            }
            if (this.timer % 3 == 0 && mob.level() instanceof ServerLevel server) {
                server.sendParticles(ParticleTypes.WITCH, mob.getX(), mob.getY() + 1.6D, mob.getZ(),
                        2, 0.3D, 0.3D, 0.3D, 0.02D);
            }
            if (mob.level() instanceof ServerLevel charge) {   // 바깥의 기운이 주술사에게 빨려 들어오고, 갈수록 많아져요
                float progress = 1.0F - (float) this.timer / (float) Math.max(1, this.total);
                int count = 1 + (int) (progress * 3.0F);
                for (int i = 0; i < count; i++) {
                    double ang = mob.getRandom().nextDouble() * Math.PI * 2.0D;
                    double rad = 1.6D + mob.getRandom().nextDouble() * 0.9D;
                    double px = mob.getX() + Math.cos(ang) * rad;
                    double pz = mob.getZ() + Math.sin(ang) * rad;
                    double py = mob.getY() + 0.2D + mob.getRandom().nextDouble() * 1.7D;
                    charge.sendParticles(ParticleTypes.ENCHANT, px, py, pz, 0,
                            mob.getX() - px, mob.getY() + 1.6D - py, mob.getZ() - pz, 1.0D);
                }
            }
            if (this.spell == BIND && target != null && mob.level() instanceof ServerLevel srv) {
                if (this.timer > 10) mob.bindSpot = target.position();   // 마지막 0.5초 전까지는 대상을 따라가요
                if (this.timer % 4 == 0) Binding.telegraph(srv, mob.bindSpot, BIND_RADIUS);   // 예고: 마법진
            }
            if (--this.timer <= 0) {
                mob.playSound(ModSounds.SHAMAN_CAST.get(), 1.2F, 1.0F);   // 모은 기운이 터져 나가는 소리
                switch (this.spell) {
                    case RALLY -> mob.rally();
                    case CURSE -> mob.curse();
                    case BIND -> mob.bind();
                    default -> mob.ward();
                }
            }
        }

        @Override
        public void stop() {
            mob.setCast(NONE);
            mob.globalCooldown = 40 + mob.getRandom().nextInt(30);
        }
    }

    /** 코앞에 붙었을 땐 지팡이로 후려쳐요 */
    static class CloseBashGoal extends MeleeAttackGoal {
        private final GoblinShaman shaman;

        CloseBashGoal(GoblinShaman shaman) {
            super(shaman, 1.0D, false);
            this.shaman = shaman;
        }

        @Override
        public boolean canUse() {
            LivingEntity target = shaman.getTarget();
            return target != null && shaman.distanceToSqr(target) < 6.25D && super.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            LivingEntity target = shaman.getTarget();
            return target != null && shaman.distanceToSqr(target) < 9.0D && super.canContinueToUse();
        }
    }

    /** 동료 고블린들 '뒤'(타겟 반대편)에 서고, 동료가 없으면 8~14칸 거리를 유지 */
    static class StayBehindGoal extends Goal {
        private final GoblinShaman mob;
        private int recalc;

        StayBehindGoal(GoblinShaman mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = mob.getTarget();
            return target != null && target.isAlive();
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void tick() {
            if (--this.recalc > 0) return;
            this.recalc = 15;
            Vec3 spot = pickSpot();
            if (spot != null) {
                mob.getNavigation().moveTo(spot.x, spot.y, spot.z, 1.0D);
            }
        }

        @Override
        public void stop() {
            mob.getNavigation().stop();
        }

        private Vec3 pickSpot() {
            LivingEntity target = mob.getTarget();
            if (target == null) return null;
            double dist = mob.distanceTo(target);

            AbstractGoblin ally = mob.allies(16.0D).stream()
                    .min(Comparator.comparingDouble(g -> g.distanceToSqr(mob))).orElse(null);
            if (ally != null) {
                Vec3 behind = ally.position().subtract(target.position());
                behind = new Vec3(behind.x, 0.0D, behind.z);
                if (behind.lengthSqr() > 1.0E-4D) {
                    Vec3 spot = ally.position().add(behind.normalize().scale(3.0D));
                    if (mob.position().distanceTo(spot) < 1.5D && dist > 5.0D) return null; // 이미 자리를 잡음
                    return spot;
                }
            }
            if (dist < 8.0D) return DefaultRandomPos.getPosAway(mob, 8, 4, target.position());
            if (dist > 14.0D) return target.position();
            return null;
        }
    }
}
