package net.qiuyu.tinkersmastermind.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

/**
 * 原版斧头打在举着的盾上不再必定破盾: Forge 的 {@code IForgeItem#canDisableShield} 默认对斧头返回 true
 * (玩家挨打挡下时 {@code Player#blockUsingShield} 用它判断). 这里给斧头补上这个方法, 返回 false,
 * 和匠魂的手斧、板斧一样改由招式的破盾等级决定 (盾值系统, 见 ShieldGuard; 原版斧头的招式文件在 data/minecraft/weapon_moves).
 * <p>
 * 只是补一个 Forge 加的方法, 名字在开发环境和正式环境里一样, 不需要 refmap.
 * 拿斧头的怪物 (卫道士等) 另有原版自己的 25% 概率破盾 ({@code Mob#maybeDisableShield}, 直接判断是不是斧头), 这里不管.
 */
@Mixin(AxeItem.class)
public abstract class AxeItemMixin {
    public boolean canDisableShield(ItemStack stack, ItemStack shield, LivingEntity entity, LivingEntity attacker) {
        return false;
    }
}
