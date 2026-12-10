package net.qiuyu.tinkersmastermind.combat.hook;

import net.minecraft.world.entity.player.Player;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import java.util.Collection;

/**
 * 使用中攻击钩子: 玩家举着盾 (使用物品期间) 用配了 using_attack 的匠魂武器按了左键
 * (见 {@link net.qiuyu.tinkersmastermind.combat.UsingAttackConfig}), 只在服务端调用, 挥空也会调用.
 * 在这一下的攻击之前调用; 攻击照常触发匠魂的近战钩子, 不会打断格挡. 工具损坏时不调用.
 */
public interface UsingAttackModifierHook {
    /**
     * 玩家在使用物品期间攻击了一下
     * @param tool     主手的武器
     * @param modifier 本词条
     * @param player   攻击的玩家
     * @param context  这一下的信息
     */
    void onUsingAttack(IToolStackView tool, ModifierEntry modifier, Player player, UsingAttackContext context);

    /** 同一个词条有多个模块实现本钩子时依次调用 */
    record AllMerger(Collection<UsingAttackModifierHook> modules) implements UsingAttackModifierHook {
        @Override
        public void onUsingAttack(IToolStackView tool, ModifierEntry modifier, Player player, UsingAttackContext context) {
            for (UsingAttackModifierHook module : modules) {
                module.onUsingAttack(tool, modifier, player, context);
            }
        }
    }
}
