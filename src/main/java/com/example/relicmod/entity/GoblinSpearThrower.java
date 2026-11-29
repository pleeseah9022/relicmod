package com.example.relicmod.entity;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import com.example.relicmod.registry.ModItems;

/** 투창 고블린: 플레이어와 거리를 유지하며 멀리서 창을 던져요 */
public class GoblinSpearThrower extends AbstractGoblin implements RangedAttackMob {

    public GoblinSpearThrower(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 7;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 12.0)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 28.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        // 플레이어가 6칸 안으로 오면 뒤로 물러나요
        this.goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Player.class, 6.0F, 1.0D, 1.3D));
        // 14칸 안에서 2초마다 창을 던져요
        this.goalSelector.addGoal(2, new RangedAttackGoal(this, 1.0D, 40, 14.0F));
        this.goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 0.9));
        this.goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 8.0f));
        this.goalSelector.addGoal(5, new RandomLookAroundGoal(this));
        addPackTargets();
    }

    private int strafeTimer;
    private int strafeDir = 1;

    @Override
    public int getArmStyle() {
        return 1;
    }

    // 던지는 사이사이 좌우로 어슬렁거리며 조준을 흐트러뜨려요
    @Override
    public void aiStep() {
        LivingEntity target = this.getTarget();
        if (target != null && this.isAggressive()) {
            double dist = this.distanceTo(target);
            if (dist > 6.5D && dist < 14.0D) {
                if (--this.strafeTimer <= 0) {
                    this.strafeDir = this.random.nextBoolean() ? 1 : -1;
                    this.strafeTimer = 20 + this.random.nextInt(30);
                }
                this.getMoveControl().strafe(0.0F, 0.5F * this.strafeDir);
            }
        }
        super.aiStep();
    }

    @Override
    protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.GOBLIN_SPEAR.get()));
    }

    @Override
    public void performRangedAttack(LivingEntity target, float power) {
        GoblinSpear spear = new GoblinSpear(this.level(), this);
        spear.setBaseDamage(3.5D); // 던진 창 한 번에 약 6 피해
        double dx = target.getX() - this.getX();
        double dy = target.getY(0.3333333333333333D) - spear.getY();
        double dz = target.getZ() - this.getZ();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        // 난이도가 높을수록 정확해요
        spear.shoot(dx, dy + horizontal * 0.2D, dz, 1.6F,
                (float) (14 - this.level().getDifficulty().getId() * 4));
        this.swing(InteractionHand.MAIN_HAND);
        this.playSound(SoundEvents.TRIDENT_THROW, 1.0F, 1.0F / (this.getRandom().nextFloat() * 0.4F + 0.8F));
        this.level().addFreshEntity(spear);
    }
}
