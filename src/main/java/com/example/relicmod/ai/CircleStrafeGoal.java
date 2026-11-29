package com.example.relicmod.ai;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * 타겟 주변을 빙글빙글 돌며 틈을 노리는 이동 (곧장 달려들지 않는 고블린다운 움직임).
 * 한참 돌다가 멈추면, 다음 AI(근접 공격)가 그 틈에 달려들어요.
 */
public class CircleStrafeGoal extends Goal {
    private final PathfinderMob mob;
    private final double speed;
    private final double minDist;
    private final double maxDist;
    private int ticksLeft;
    private int cooldown;
    private int direction = 1;

    public CircleStrafeGoal(PathfinderMob mob, double speed, double minDist, double maxDist) {
        this.mob = mob;
        this.speed = speed;
        this.minDist = minDist;
        this.maxDist = maxDist;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (this.cooldown > 0) {
            this.cooldown--;
            return false;
        }
        LivingEntity target = mob.getTarget();
        if (target == null || !target.isAlive()) return false;
        double dist = mob.distanceTo(target);
        return dist >= minDist && dist <= maxDist && mob.getRandom().nextInt(8) == 0;
    }

    @Override
    public boolean canContinueToUse() {
        LivingEntity target = mob.getTarget();
        return this.ticksLeft > 0 && target != null && target.isAlive()
                && mob.distanceTo(target) <= maxDist + 3.0D;
    }

    @Override
    public void start() {
        this.ticksLeft = 25 + mob.getRandom().nextInt(30);
        this.direction = mob.getRandom().nextBoolean() ? 1 : -1;
    }

    @Override
    public void tick() {
        this.ticksLeft--;
        LivingEntity target = mob.getTarget();
        if (target == null) return;

        mob.getLookControl().setLookAt(target, 30.0F, 30.0F);

        // 5틱마다 '타겟 둘레의 옆 지점'으로 이동 목표를 갱신
        if (this.ticksLeft % 5 == 0) {
            Vec3 fromTarget = mob.position().subtract(target.position());
            double radius = Mth.clamp(Math.sqrt(fromTarget.x * fromTarget.x + fromTarget.z * fromTarget.z), 3.0D, 5.0D);
            double angle = Math.atan2(fromTarget.z, fromTarget.x) + this.direction * 0.55D;
            double tx = target.getX() + Math.cos(angle) * radius;
            double tz = target.getZ() + Math.sin(angle) * radius;
            mob.getNavigation().moveTo(tx, mob.getY(), tz, speed);
        }
        // 가끔 깡충 뛰어요
        if (mob.getRandom().nextInt(30) == 0) {
            mob.getJumpControl().jump();
        }
    }

    @Override
    public void stop() {
        this.cooldown = 40 + mob.getRandom().nextInt(60);
        mob.getNavigation().stop();
    }
}
