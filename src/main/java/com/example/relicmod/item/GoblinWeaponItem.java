package com.example.relicmod.item;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.fml.DistExecutor;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 몬스터 무기 공통 기반.
 *  - 바닐라 무기처럼 '공격 피해 / 공격 속도'가 툴팁에 표시돼요
 *  - Shift: 능력 설명 (키: <아이템>.ability1, ability2 ...)
 *  - Ctrl : 아이템 설명 (키: <아이템>.lore1, lore2 ...)
 * 새 몬스터 무기를 만들 땐 이 클래스를 상속하고 몬스터와 똑같은 능력을 use()에 넣으면 돼요.
 */
public abstract class GoblinWeaponItem extends Item {
    private final Multimap<Attribute, AttributeModifier> attributes;
    private final int abilityLines;
    private final int loreLines;

    /**
     * @param damage 툴팁에 표시될 공격 피해 (예: 5.0)
     * @param speed  툴팁에 표시될 공격 속도 (예: 1.6)
     */
    protected GoblinWeaponItem(Properties props, double damage, double speed, int abilityLines, int loreLines) {
        super(props);
        this.abilityLines = abilityLines;
        this.loreLines = loreLines;
        ImmutableMultimap.Builder<Attribute, AttributeModifier> builder = ImmutableMultimap.builder();
        // 플레이어 기본값(피해 1, 속도 4)에 더해지는 값이라 표시값에서 빼서 넣어요
        builder.put(Attributes.ATTACK_DAMAGE, new AttributeModifier(
                BASE_ATTACK_DAMAGE_UUID, "Weapon modifier", damage - 1.0D, AttributeModifier.Operation.ADDITION));
        builder.put(Attributes.ATTACK_SPEED, new AttributeModifier(
                BASE_ATTACK_SPEED_UUID, "Weapon modifier", speed - 4.0D, AttributeModifier.Operation.ADDITION));
        this.attributes = builder.build();
    }

    @Override
    public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
        return slot == EquipmentSlot.MAINHAND ? this.attributes : super.getDefaultAttributeModifiers(slot);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        boolean shift = isKeyDown(false);
        boolean ctrl = isKeyDown(true);

        if (shift) {
            for (int i = 1; i <= this.abilityLines; i++) {
                tooltip.add(Component.translatable(this.getDescriptionId() + ".ability" + i));
            }
        }
        if (ctrl) {
            for (int i = 1; i <= this.loreLines; i++) {
                tooltip.add(Component.translatable(this.getDescriptionId() + ".lore" + i));
            }
        }
        if (!shift && !ctrl) {
            tooltip.add(Component.translatable("tooltip.relicmod.hint"));
        }
    }

    /** 클라이언트에서만 키 입력을 읽어요 (서버에서는 항상 false) */
    private static boolean isKeyDown(boolean ctrl) {
        return DistExecutor.<Boolean>unsafeRunForDist(
                () -> () -> ctrl ? Screen.hasControlDown() : Screen.hasShiftDown(),
                () -> () -> false);
    }
}
