package net.qiuyu.tinkersmastermind.combat.hook;

import net.qiuyu.tinkersmastermind.combat.ChargeAttackModule;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import javax.annotation.Nullable;
import java.util.Collection;

/**
 * 查找工具上的蓄力攻击配置 ({@link ChargeAttackModule}), 两端都会调用. 蓄力攻击模块自己实现本钩子, 一般不需要另外实现.
 * 工具上有多个时, 按词条顺序取第一个 (长按左键); 长按右键由匠魂按词条顺序决定谁响应右键.
 */
public interface ChargeAttackHook {
    /**
     * 这个词条为这种输入提供的蓄力攻击
     * @return 没有时为 null
     */
    @Nullable
    ChargeAttackModule getChargeAttack(IToolStackView tool, ModifierEntry modifier, ChargeAttackModule.Input input);

    /** 同一个词条有多个模块实现本钩子时取第一个不为 null 的 */
    record FirstMerger(Collection<ChargeAttackHook> modules) implements ChargeAttackHook {
        @Nullable
        @Override
        public ChargeAttackModule getChargeAttack(IToolStackView tool, ModifierEntry modifier, ChargeAttackModule.Input input) {
            for (ChargeAttackHook module : modules) {
                ChargeAttackModule found = module.getChargeAttack(tool, modifier, input);
                if (found != null) {
                    return found;
                }
            }
            return null;
        }
    }
}
