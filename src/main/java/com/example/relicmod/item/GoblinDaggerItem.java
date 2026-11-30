package com.example.relicmod.item;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * 단검 고블린의 단검: 매우 빠른 공격 속도 + 우클릭하면 뒤로 훌쩍 물러나는 '치고 빠지기'
 * (단검 고블린이 쓰는 전술을 플레이어도 그대로 쓸 수 있어요)
 */
public class GoblinDaggerItem extends GoblinWeaponItem {

    public GoblinDaggerItem(Properties props) {
        super(props, 3.5D, 2.4D, 2, 1);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        stack.hurtAndBreak(1, attacker, e -> e.broadcastBreakEvent(EquipmentSlot.MAINHAND));
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }

        // 바라보는 반대 방향으로 훌쩍 (살짝 위로 떠서 장애물도 넘어요)
        Vec3 look = player.getLookAngle();
        Vec3 back = new Vec3(-look.x, 0.0D, -look.z);
        back = back.lengthSqr() < 1.0E-4D ? Vec3.ZERO : back.normalize().scale(0.95D);
        player.setDeltaMovement(back.x, 0.32D, back.z);
        player.hasImpulse = true;

        if (level instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.1D, player.getZ(),
                    8, 0.3D, 0.05D, 0.3D, 0.02D);
            server.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP,
                    SoundSource.PLAYERS, 0.8F, 1.5F);
            stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
        }
        player.getCooldowns().addCooldown(this, 40); // 2초
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }
}
