package net.qiuyu.tinkersmastermind.combat.hook;

import net.qiuyu.tinkersmastermind.combat.StanceModule;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import javax.annotation.Nullable;
import java.util.Collection;

/**
 * 查找发起这次使用的词条上的架势 ({@link StanceModule}), 判断玩家是否处在架势中时调用. 架势模块自己实现本钩子, 一般不需要另外实现.
 */
public interface StanceHook {
    /**
     * 这个词条提供的架势
     * @return 没有时为 null
     */
    @Nullable
    StanceModule getStance(IToolStackView tool, ModifierEntry modifier);

    /** 同一个词条有多个模块实现本钩子时取第一个不为 null 的 */
    record FirstMerger(Collection<StanceHook> modules) implements StanceHook {
        @Nullable
        @Override
        public StanceModule getStance(IToolStackView tool, ModifierEntry modifier) {
            for (StanceHook module : modules) {
                StanceModule found = module.getStance(tool, modifier);
                if (found != null) {
                    return found;
                }
            }
            return null;
        }
    }
}
