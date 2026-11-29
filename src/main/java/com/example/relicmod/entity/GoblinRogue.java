package com.example.relicmod.entity;

import com.example.relicmod.registry.ModItems;
import com.example.relicmod.ai.CircleStrafeGoal;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.damagesource.DamageSource;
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

/** 단검 고블린: 한 번 찌르고 도망갔다가 다시 돌아와 찌르는 치고 빠지기 몹 */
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

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new FleeAfterHitGoal(this, 1.4D));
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

    // 공격이 맞으면 1.5~2.5초 동안 도망쳐요
    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit) {
            this.fleeTicks = 30 + this.random.nextInt(20);
        }
        return hit;
    }

    // 플레이어에게 한 대 맞으면 놀라서 도망쳐요
    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean result = super.hurt(source, amount);
        if (result && source.getEntity() instanceof Player) {
            this.fleeTicks = 50 + this.random.nextInt(30);
        }
        return result;
    }

    private LivingEntity getThreat() {
        return this.getTarget() != null ? this.getTarget() : this.getLastHurtByMob();
    }

    /** 위협(타겟 또는 나를 때린 상대)에게서 멀어지는 쪽으로 달리는 AI */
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
