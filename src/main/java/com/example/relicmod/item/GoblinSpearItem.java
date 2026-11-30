package com.example.relicmod.item;

import com.example.relicmod.entity.GoblinSpear;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/** 투창 고블린의 창: 근접 찌르기(피해 5) + 우클릭을 길게 눌렀다 떼면 던지기 */
public class GoblinSpearItem extends GoblinWeaponItem {

    public GoblinSpearItem(Properties props) {
        super(props, 5.0D, 1.4D, 3, 1);
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.SPEAR; // 삼지창과 같은 '던질 준비' 자세와 당기는 애니메이션
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 72000;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        if (!(entity instanceof Player player)) return;
        int charge = this.getUseDuration(stack) - timeLeft;
        if (charge < 8) return; // 너무 짧게 누르면 취소

        if (!level.isClientSide) {
            float power = 1.4F + Math.min(charge, 20) / 20.0F * 1.1F; // 오래 당길수록 빠르게 (1.4~2.5)
            GoblinSpear spear = new GoblinSpear(level, player);
            spear.setBaseDamage(3.0D);
            spear.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, power, 1.0F);
            spear.pickup = player.getAbilities().instabuild
                    ? AbstractArrow.Pickup.CREATIVE_ONLY : AbstractArrow.Pickup.ALLOWED;
            level.addFreshEntity(spear);
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, 1.0F, 1.0F);
        }
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        player.getCooldowns().addCooldown(this, 10);
    }
}
