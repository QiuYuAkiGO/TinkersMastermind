package net.qiuyu.tinkersmastermind.combat.hook;

import net.minecraft.world.entity.player.Player;
import net.qiuyu.tinkersmastermind.combat.WeaponMove;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import javax.annotation.Nullable;
import java.util.Collection;

/**
 * 选招钩子 {@code tinkersmastermind:move_select}: 出招前, 输入和第几下已经定了、还没取招式时调用, 词条可以把这一下换成别的招式.
 * 用来做跨输入的连段分支, 例如剑"跳劈后接左键"出劈 + 剑花. 上一招从 {@link MoveSelectContext#previous()} 拿.
 * <p>
 * 两端都调用: 客户端按下攻击键预测时 (马上播动作), 服务端复核后 (定伤害, 转发给周围玩家). 两端各按自己记的上一招算,
 * 所以实现只能看上下文里的信息和工具本身, 不要用只有一端才有的东西. 服务端的上一招窗口多容忍 2 tick, 抵消网络抖动.
 * 按词条顺序, 第一个不为 null 的生效.
 */
public interface MoveSelectModifierHook {
    /**
     * @param tool     出招的工具
     * @param modifier 本词条
     * @param player   出招的玩家
     * @param context  这一下的输入、第几下、招式文件给的招式, 和上一招
     * @return 换成的招式, 不换时为 null
     */
    @Nullable
    WeaponMove selectMove(IToolStackView tool, ModifierEntry modifier, Player player, MoveSelectContext context);

    /** 同一个词条有多个模块实现本钩子时取第一个不为 null 的 */
    record FirstMerger(Collection<MoveSelectModifierHook> modules) implements MoveSelectModifierHook {
        @Nullable
        @Override
        public WeaponMove selectMove(IToolStackView tool, ModifierEntry modifier, Player player, MoveSelectContext context) {
            for (MoveSelectModifierHook module : modules) {
                WeaponMove move = module.selectMove(tool, modifier, player, context);
                if (move != null) {
                    return move;
                }
            }
            return null;
        }
    }
}
