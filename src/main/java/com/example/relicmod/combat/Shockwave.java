package com.example.relicmod.combat;

import com.example.relicmod.RelicMod;
import com.example.relicmod.network.ModNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * 땅 내려치기 충격파: 피해 + 밀쳐내기 + 소리/파편 + 화면 흔들림 + 지면 블록이 물결처럼 튀어 오르는 효과.
 * 오크 고블린과 플레이어의 고블린 방망이가 똑같이 사용해요.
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
        for (double radius : new double[]{1.5D, 3.0D, 4.5D}) {
            for (int i = 0; i < 16; i++) {
                double angle = i * Math.PI / 8.0D;
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, below),
                        source.getX() + Math.cos(angle) * radius,
                        source.getY() + 0.1D,
                        source.getZ() + Math.sin(angle) * radius,
                        3, 0.15D, 0.1D, 0.15D, 0.08D);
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
        ModNetwork.sendShake(level, source.position(), 14);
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

    /** 내려친 자리에서 2틱마다 한 겹씩 바깥(반경 1→4칸)으로 퍼지는 블록 물결 */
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
                if (ring <= 4) {
                    launchRing(ring);
                }
            }
            this.tick++;
            if (this.tick > 10) {
                this.done = true;
            }
        }

        private void launchRing(int radius) {
            // 몹 griefing 규칙이 꺼져 있으면 지형은 건드리지 않아요
            if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) return;

            Set<BlockPos> used = new HashSet<>();
            int count = radius * 6;
            for (int i = 0; i < count; i++) {
                double angle = 2.0D * Math.PI * i / count;
                int x = origin.getX() + (int) Math.round(Math.cos(angle) * radius);
                int z = origin.getZ() + (int) Math.round(Math.sin(angle) * radius);
                BlockPos ground = findGround(x, origin.getY() - 1, z);
                if (ground == null || !used.add(ground)) continue;

                // 위에 누가 서 있으면 건너뛰어요 (블록이 다시 내려앉으며 끼는 일을 막아요)
                AABB above = new AABB(ground.above()).inflate(0.1D, 0.5D, 0.1D);
                if (!level.getEntitiesOfClass(LivingEntity.class, above).isEmpty()) continue;

                BlockState state = level.getBlockState(ground);
                FallingBlockEntity block = FallingBlockEntity.fall(level, ground, state);
                block.dropItem = false;
                block.setDeltaMovement(0.0D,
                        0.28D - radius * 0.03D + level.getRandom().nextDouble() * 0.08D, 0.0D);
                block.hurtMarked = true;
            }
        }

        private BlockPos findGround(int x, int baseY, int z) {
            for (int dy = 1; dy >= -2; dy--) {
                BlockPos pos = new BlockPos(x, baseY + dy, z);
                if (canLaunch(pos)) return pos;
            }
            return null;
        }

        /** 튀어 오를 수 있는 '지표면의 단단한 일반 블록'인지 */
        private boolean canLaunch(BlockPos pos) {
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
    }
}
