package net.qiuyu.tinkersmastermind.combat.hook;

import net.qiuyu.tinkersmastermind.combat.ActionState;
import net.qiuyu.tinkersmastermind.combat.InputType;
import net.qiuyu.tinkersmastermind.combat.WeaponMove;

import javax.annotation.Nullable;

/**
 * 选招时的信息, 见 {@link MoveSelectModifierHook}.
 * @param input    这一下的输入
 * @param step     这一下是这种输入的第几下, 从 0 开始 (换了输入就是 0)
 * @param move     招式文件给的招式
 * @param previous 上一招, 已经过了它的连段窗口或还没出过招时为 null
 */
public record MoveSelectContext(InputType input, int step, WeaponMove move, @Nullable ActionState.PreviousSwing previous) {
    /** 上一招是不是这种输入 (还在窗口内) */
    public boolean after(InputType previousInput) {
        return previous != null && previous.input() == previousInput;
    }
}
