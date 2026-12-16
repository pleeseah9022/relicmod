package com.example.relicmod.entity;

import com.example.relicmod.combat.Summoning;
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
 *  - 소환: 고블린 2마리를 불러내요 (30초 뒤 사라짐, 전리품 없음, 주변 최대 4마리)
 *  - 방어: 플레이어가 바짝 붙으면 충격파로 밀어내고 연기와 함께 순간이동
 * 주문은 한 번에 하나만, 사이에 쉬는 시간이 있어요.
 */
public class GoblinShaman extends AbstractGoblin {
    private static final EntityDataAccessor<Integer> CAST =
            SynchedEntityData.defineId(GoblinShaman.class, EntityDataSerializers.INT);

    private static final int NONE = 0;
    private static final int RALLY = 1;
    private static final int CURSE = 2;
    private static final int SUMMON = 3;
    private static final int WARD = 4;

    private int globalCooldown = 60;
    private int rallyCooldown = 60;
    private int curseCooldown = 40;
    private int summonCooldown = 160;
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
        return this.getCastType() == SUMMON;  // 몸을 숙여 땅에 마력을 불어넣음
    }

    @Override
    protected PlayState chooseAnimation(AnimationState<AbstractGoblin> state) {
        switch (this.getCastType()) {   // 주문마다 지팡이로 땅을 찍는 방식이 달라요
            case RALLY: return play(state, "cast_rally", HOLD);
            case CURSE: return play(state, "cast_curse", HOLD);
            case SUMMON: return play(state, "cast_summon", HOLD);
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
        if (this.summonCooldown > 0) this.summonCooldown--;
        if (this.wardCooldown > 0) this.wardCooldown--;
        super.aiStep();
    }

    // ---------------- 주문 ----------------

    /** 주변의 적대 고블린 동료들 (주술사 자신 제외) */
    private List<AbstractGoblin> allies(double range) {
        AABB box = this.getBoundingBox().inflate(range);
        return this.level().getEntitiesOfClass(AbstractGoblin.class, box,
                g -> g != this && g.isAlive() && !g.isAllied() && !(g instanceof GoblinShaman));
    }

    private int countSummons() {
        return this.level().getEntitiesOfClass(Goblin.class, this.getBoundingBox().inflate(40.0D),
                g -> g.isSummoned() && !g.isAllied() && g.isAlive()).size();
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

    private void summon() {
        if (!(this.level() instanceof ServerLevel server)) return;
        int room = 4 - countSummons();
        if (room > 0) {
            Summoning.summonGoblins(server, this.position(), Math.min(2, room), null, this.getTarget(), 600);
            this.playSound(SoundEvents.EVOKER_PREPARE_SUMMON, 1.0F, 1.0F);
        }
        this.summonCooldown = 500 + this.random.nextInt(200); // 25~35초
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
            if (mob.summonCooldown <= 0 && dist >= 5.0D && dist <= 22.0D
                    && mob.countSummons() < 4 && r.nextInt(4) == 0) return SUMMON;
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
            this.timer = switch (this.spell) {
                case RALLY -> 20;
                case CURSE -> 12;
                case SUMMON -> 30;
                default -> 6;
            };
            mob.setCast(this.spell);
            mob.getNavigation().stop();
            mob.playSound(ModSounds.SHAMAN_CAST.get(), 1.0F, 1.0F);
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
            if (--this.timer <= 0) {
                switch (this.spell) {
                    case RALLY -> mob.rally();
                    case CURSE -> mob.curse();
                    case SUMMON -> mob.summon();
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
