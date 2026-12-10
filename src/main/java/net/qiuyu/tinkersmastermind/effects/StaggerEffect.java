package net.qiuyu.tinkersmastermind.effects;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * 踉跄: 期间不能用物品 (右键: 举盾、拉弓、吃喝、匠魂的右键技能等), 也不能用武器的特殊技 (蓄力攻击、连段分支等).
 * 效果本身不改属性, 限制都在 {@link net.qiuyu.tinkersmastermind.combat.Stagger} 里
 */
public class StaggerEffect extends MobEffect {
    public StaggerEffect() {
        super(MobEffectCategory.HARMFUL, 0xC8A35A);
    }
}
