package com.example.relicmod.combat;

import com.example.relicmod.RelicMod;
import com.example.relicmod.network.ModNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.Predicate;

/**
 * 땅 내려치기 충격파: 피해 + 밀쳐내기 + 소리/파편 + 오래 가는 화면 흔들림(지진) + 바깥으로 퍼지는 먼지 물결.
 * 지형은 부수지 않아요. (블록이 부서지는 건 바위가 떨어진 자리뿐이에요)
 * 오크 고블린과 플레이어의 오크 건틀릿이 똑같이 사용해요.
 */
@Mod.EventBusSubscriber(modid = RelicMod.MODID)
public final class Shockwave {
    private static final double RADIUS = 5.0D;
    private static final List<Wave> WAVES = new ArrayList<>();

    private Shockwave() {
    }

    /** source 주변에 충격파를 일으켜요. targets가 true인 대상만 피해를 입어요 */
    public static void slam(ServerLevel level, LivingEntity source, float damage,
                            Predicate<LivingEntity> targets) {
        level.playSound(null, source.blockPosition(), SoundEvents.GENERIC_EXPLODE,
                source.getSoundSource(), 1.2F, 0.6F);
        level.playSound(null, source.blockPosition(), SoundEvents.ANVIL_LAND,
                source.getSoundSource(), 1.0F, 0.5F);

        BlockState below = level.getBlockState(source.blockPosition().below());
        if (below.isAir()) {
            below = Blocks.DIRT.defaultBlockState();
        }
        for (double radius : new double[]{1.0D, 2.0D}) {   // 내려친 자리에서 먼지가 확 퍼져요
            for (int i = 0; i < 16; i++) {
                double angle = i * Math.PI / 8.0D;
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, below),
                        source.getX() + Math.cos(angle) * radius, source.getY() + 0.1D, source.getZ() + Math.sin(angle) * radius,
                        4, 0.15D, 0.1D, 0.15D, 0.12D);
            }
        }

        DamageSource damageSource = source instanceof Player player
                ? level.damageSources().playerAttack(player)
                : level.damageSources().mobAttack(source);

        AABB box = source.getBoundingBox().inflate(RADIUS, 1.5D, RADIUS);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != source && targets.test(e))) {
            if (victim.distanceTo(source) > RADIUS) continue;
            if (victim.getY() > source.getY() + 1.0D) continue; // 점프하면 피할 수 있어요
            victim.hurt(damageSource, damage);
            Vec3 push = victim.position().subtract(source.position());
            push = new Vec3(push.x, 0.0D, push.z);
            if (push.lengthSqr() > 1.0E-4D) {
                push = push.normalize().scale(0.6D);
            }
            victim.push(push.x, 0.55D, push.z);
            victim.hurtMarked = true;
        }

        WAVES.add(new Wave(level, source.blockPosition()));
        ModNetwork.sendShake(level, source.position(), 26);   // 지진처럼 길게 흔들려요
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.level.isClientSide || WAVES.isEmpty()) return;
        Iterator<Wave> it = WAVES.iterator();
        while (it.hasNext()) {
            Wave wave = it.next();
            if (wave.level != event.level) continue;
            wave.step();
            if (wave.done) {
                it.remove();
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        WAVES.clear();
    }

    /** 2틱마다 한 겹씩 바깥(반경 1→5칸)으로 퍼지는 먼지/파편 물결 + 마지막에 작은 여진. 블록은 그대로예요 */
    private static final class Wave {
        private final ServerLevel level;
        private final BlockPos origin;
        private int tick;
        private boolean done;

        private Wave(ServerLevel level, BlockPos origin) {
            this.level = level;
            this.origin = origin;
        }

        private void step() {
            if (this.tick % 2 == 0) {
                int ring = this.tick / 2 + 1;
                if (ring <= 5) {
                    emitRing(ring);
                }
            }
            if (this.tick == 14) {   // 여진
                ModNetwork.sendShake(level, Vec3.atCenterOf(origin), 10);
                level.playSound(null, origin, SoundEvents.DEEPSLATE_BREAK, SoundSource.HOSTILE, 0.8F, 0.5F);
            }
            this.tick++;
            if (this.tick > 16) {
                this.done = true;
            }
        }

        private void emitRing(int radius) {
            int count = radius * 8;
            for (int i = 0; i < count; i++) {
                double angle = 2.0D * Math.PI * i / count;
                double x = origin.getX() + 0.5D + Math.cos(angle) * radius;
                double z = origin.getZ() + 0.5D + Math.sin(angle) * radius;
                BlockPos ground = findGround(Mth.floor(x), origin.getY() - 1, Mth.floor(z));
                if (ground == null) continue;
                BlockState state = level.getBlockState(ground);
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                        x, ground.getY() + 1.05D, z, 3, 0.2D, 0.05D, 0.2D, 0.18D);
                if (i % 3 == 0) {
                    level.sendParticles(ParticleTypes.POOF, x, ground.getY() + 1.1D, z, 1, 0.1D, 0.05D, 0.1D, 0.02D);
                }
            }
            level.playSound(null, origin, SoundEvents.GRAVEL_BREAK, SoundSource.HOSTILE, 0.7F, 0.5F + 0.1F * radius);
        }

        private BlockPos findGround(int x, int baseY, int z) {
            for (int dy = 1; dy >= -2; dy--) {
                BlockPos pos = new BlockPos(x, baseY + dy, z);
                BlockState s = level.getBlockState(pos);
                if (!s.isAir() && !s.is(BlockTags.LEAVES) && s.getFluidState().isEmpty()
                        && level.getBlockState(pos.above()).isAir()) {
                    return pos;
                }
            }
            return null;
        }
    }
}
