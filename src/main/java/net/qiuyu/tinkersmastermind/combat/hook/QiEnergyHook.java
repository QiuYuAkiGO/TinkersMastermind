package net.qiuyu.tinkersmastermind.combat.hook;

import net.qiuyu.tinkersmastermind.combat.QiEnergyModule;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import javax.annotation.Nullable;
import java.util.Collection;

/**
 * 查找工具上的储气配置 ({@link QiEnergyModule}). 储气模块自己实现本钩子, 一般不需要另外实现. 工具上有多个时按词条顺序取第一个.
 */
public interface QiEnergyHook {
    /**
     * 这个词条提供的储气
     * @return 没有时为 null
     */
    @Nullable
    QiEnergyModule getQiEnergy(IToolStackView tool, ModifierEntry modifier);

    /** 同一个词条有多个模块实现本钩子时取第一个不为 null 的 */
    record FirstMerger(Collection<QiEnergyHook> modules) implements QiEnergyHook {
        @Nullable
        @Override
        public QiEnergyModule getQiEnergy(IToolStackView tool, ModifierEntry modifier) {
            for (QiEnergyHook module : modules) {
                QiEnergyModule found = module.getQiEnergy(tool, modifier);
                if (found != null) {
                    return found;
                }
            }
            return null;
        }
    }
}
