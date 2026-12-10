package net.qiuyu.tinkersmastermind.combat.hook;

import net.minecraft.world.entity.Entity;
import net.qiuyu.tinkersmastermind.combat.InputType;
import net.qiuyu.tinkersmastermind.combat.WeaponMove;

import javax.annotation.Nullable;

/**
 * 一次出招的信息, 见 {@link SwingModifierHook}.
 * @param input  这一招的输入
 * @param step   连段的第几下, 从 0 开始
 * @param move     这一招, 来自武器的招式文件, 或者被选招钩子换掉的 (连段分支)
 * @param target   打中的实体, 挥空时为 null
 * @param cooldown 出招前的攻击冷却 (0~1), 跟着这一下的额外攻击 (范围伤害等) 用
 */
public record SwingContext(InputType input, int step, WeaponMove move, @Nullable Entity target, float cooldown) {
    /** 是否打中了实体 */
    public boolean hit() {
        return target != null;
    }
}
