package com.example.relicmod.item;

import com.example.relicmod.entity.GoblinSpear;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import java.util.function.Consumer;

/**
 * 투창 고블린의 창: 근접 찌르기(피해 5) + 우클릭을 길게 눌렀다 떼면 던지기.
 *  - 누르는 동안: 삼지창처럼 어깨 위로 창을 들고 당겨요
 *  - 놓는 순간: 팔을 휘두르며 던지고, 창은 손 쪽 어깨 높이에서 조준점을 향해 날아가요
 *  - 1인칭에서는 창이 손에서 화면 앞쪽으로 쭉 뻗어 나가며 사라져요
 */
public class GoblinSpearItem extends GoblinWeaponItem {
    private static final String THROWN_AT = "relic_thrown_at";   // 던진 시각 (손에서 날아가는 모습을 보여준 뒤 사라지게 해요)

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

        InteractionHand hand = player.getUsedItemHand();
        if (!level.isClientSide) {
            float power = 1.4F + Math.min(charge, 20) / 20.0F * 1.1F; // 오래 당길수록 빠르게 (1.4~2.5)
            Vec3 eye = player.getEyePosition();
            Vec3 look = player.getLookAngle();
            Vec3 right = look.cross(new Vec3(0.0D, 1.0D, 0.0D));
            right = right.lengthSqr() < 1.0E-4D ? Vec3.ZERO : right.normalize();
            double side = ((hand == InteractionHand.MAIN_HAND) == (player.getMainArm() == HumanoidArm.RIGHT)) ? 1.0D : -1.0D;
            // 던지는 손 쪽 어깨 높이 앞에서 시작
            Vec3 spawn = eye.add(right.scale(0.35D * side)).add(look.scale(0.6D)).add(0.0D, -0.25D, 0.0D);

            GoblinSpear spear = new GoblinSpear(level, player);
            spear.setBaseDamage(3.0D);
            spear.setPos(spawn.x, spawn.y, spawn.z);
            Vec3 aim = eye.add(look.scale(40.0D)).subtract(spawn).normalize();   // 조준점을 향해 날아가요
            spear.shoot(aim.x, aim.y, aim.z, power, 0.5F);
            spear.pickup = player.getAbilities().instabuild
                    ? AbstractArrow.Pickup.CREATIVE_ONLY : AbstractArrow.Pickup.ALLOWED;
            level.addFreshEntity(spear);
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, 1.0F, 1.0F);
        }
        player.swing(hand, true);   // 던지는 팔 동작
        if (!player.getAbilities().instabuild) {
            if (stack.getCount() > 1) {
                stack.shrink(1);
            } else {
                stack.getOrCreateTag().putLong(THROWN_AT, level.getGameTime());   // 몇 틱 뒤에 사라져요
            }
        }
        player.getCooldowns().addCooldown(this, 12);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        super.inventoryTick(stack, level, entity, slot, selected);
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains(THROWN_AT) && !level.isClientSide
                && level.getGameTime() >= tag.getLong(THROWN_AT) + 4L) {
            stack.shrink(1);
        }
    }

    /** 1인칭: 던진 직후 4틱 동안, 창이 손에서 화면 앞쪽으로 쭉 뻗어 나가며 작아져요 */
    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            @Override
            public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm, ItemStack stack,
                                                   float partialTick, float equipProcess, float swingProcess) {
                CompoundTag tag = stack.getTag();
                if (swingProcess <= 0.0F || tag == null || !tag.contains(THROWN_AT)) return false;
                int side = arm == HumanoidArm.RIGHT ? 1 : -1;
                float t = Math.min(1.0F, swingProcess / 0.55F);
                pose.translate(side * 0.56F, -0.52F, -0.72F);                 // 바닐라와 같은 기본 위치
                pose.translate(side * -0.12F * t, 0.2F * t, -1.8F * t);       // 앞으로 쭉
                pose.mulPose(Axis.XP.rotationDegrees(-60.0F + 30.0F * t));
                pose.mulPose(Axis.YP.rotationDegrees(side * 35.0F));
                float s = Math.max(0.01F, 1.0F - t * t);                       // 멀어지며 작아져요
                pose.scale(s, s, s);
                return true;
            }
        });
    }
}
