package net.qiuyu.tinkersmastermind.combat.hook;

import net.minecraft.world.entity.player.Player;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import java.util.Collection;

/**
 * 出招钩子: 玩家用配了招式的匠魂武器出了一招, 只在服务端调用, 挥空也会调用.
 * 匠魂自己的近战钩子只在打中实体时触发, 而且分不清这一下是什么输入, 招式相关的词条用这个钩子.
 * <ul>
 *   <li>打中: 在原版攻击结算伤害之前调用 (AttackEntityEvent 之后), {@link SwingContext#target()} 为被打的实体.</li>
 *   <li>挥空: 收到客户端的出招包时调用, target 为 null.</li>
 * </ul>
 * 工具损坏时不调用.
 */
public interface SwingModifierHook {
    /**
     * 玩家出了一招
     * @param tool     出招的工具
     * @param modifier 本词条
     * @param player   出招的玩家
     * @param context  这一招的信息
     */
    void onSwing(IToolStackView tool, ModifierEntry modifier, Player player, SwingContext context);

    /** 同一个词条有多个模块实现本钩子时依次调用 */
    record AllMerger(Collection<SwingModifierHook> modules) implements SwingModifierHook {
        @Override
        public void onSwing(IToolStackView tool, ModifierEntry modifier, Player player, SwingContext context) {
            for (SwingModifierHook module : modules) {
                module.onSwing(tool, modifier, player, context);
            }
        }
    }
}
