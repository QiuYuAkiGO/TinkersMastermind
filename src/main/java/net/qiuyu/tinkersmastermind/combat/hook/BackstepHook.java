package net.qiuyu.tinkersmastermind.combat.hook;

import net.qiuyu.tinkersmastermind.combat.BackstepModule;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import javax.annotation.Nullable;
import java.util.Collection;

/**
 * 查找工具上的后撤步配置 ({@link BackstepModule}), 客户端检查按键时调用. 后撤步模块自己实现本钩子, 一般不需要另外实现.
 * 工具上有多个时按词条顺序取第一个.
 */
public interface BackstepHook {
    /**
     * 这个词条为这种输入提供的后撤步
     * @return 没有时为 null
     */
    @Nullable
    BackstepModule getBackstep(IToolStackView tool, ModifierEntry modifier, BackstepModule.Input input);

    /** 同一个词条有多个模块实现本钩子时取第一个不为 null 的 */
    record FirstMerger(Collection<BackstepHook> modules) implements BackstepHook {
        @Nullable
        @Override
        public BackstepModule getBackstep(IToolStackView tool, ModifierEntry modifier, BackstepModule.Input input) {
            for (BackstepHook module : modules) {
                BackstepModule found = module.getBackstep(tool, modifier, input);
                if (found != null) {
                    return found;
                }
            }
            return null;
        }
    }
}
