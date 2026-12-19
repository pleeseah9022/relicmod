package com.example.relicmod.combat;

import com.example.relicmod.registry.ModEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.function.Predicate;

/** 속박 주문: 주술사와 플레이어 지팡이가 함께 써요 */
public final class Binding {
    private static final DustParticleOptions PURPLE = new DustParticleOptions(new Vector3f(0.62F, 0.30F, 0.92F), 1.2F);
    private static final BlockParticleOption CHAIN = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.CHAIN.defaultBlockState());

    private Binding() {
    }

    /** center 주변 radius 안의 대상(filter 통과)을 ticks 동안 속박해요. 묶은 수를 돌려줘요 */
    public static int bindArea(ServerLevel level, Vec3 center, double radius, Predicate<LivingEntity> filter, int ticks) {
        AABB box = new AABB(center.x - radius, center.y - 1.5D, center.z - radius,
                center.x + radius, center.y + 2.5D, center.z + radius);
        int count = 0;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, x -> x.isAlive() && filter.test(x))) {
            double dx = e.getX() - center.x;
            double dz = e.getZ() - center.z;
            if (dx * dx + dz * dz > radius * radius) continue;
            e.addEffect(new MobEffectInstance(ModEffects.BINDING.get(), ticks, 0, false, true, true));
            if (e instanceof Mob mob) mob.getNavigation().stop();
            level.sendParticles(CHAIN, e.getX(), e.getY() + e.getBbHeight() * 0.5D, e.getZ(), 14, 0.35D, e.getBbHeight() * 0.35D, 0.35D, 0.06D);   // 사슬 조각이 튀어요
            count++;
        }
        ring(level, center, radius, 28, PURPLE);
        level.sendParticles(CHAIN, center.x, center.y + 0.5D, center.z, 40, radius * 0.5D, 0.6D, radius * 0.5D, 0.08D);
        level.playSound(null, BlockPos.containing(center), SoundEvents.CHAIN_PLACE, SoundSource.HOSTILE, 1.2F, 0.7F);
        return count;
    }

    /** 발동 전 예고: 바닥에 초록 마법진 */
    public static void telegraph(ServerLevel level, Vec3 center, double radius) {
        ring(level, center, radius, 20, PURPLE);
    }

    private static void ring(ServerLevel level, Vec3 c, double r, int points, ParticleOptions particle) {
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2.0D * i / points;
            level.sendParticles(particle, c.x + Math.cos(a) * r, c.y + 0.1D, c.z + Math.sin(a) * r, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }
}
