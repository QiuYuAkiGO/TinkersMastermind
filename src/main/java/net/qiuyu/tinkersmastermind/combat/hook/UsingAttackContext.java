package net.qiuyu.tinkersmastermind.combat.hook;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.qiuyu.tinkersmastermind.combat.WeaponMove;

import javax.annotation.Nullable;

/**
 * 一次使用中攻击的信息, 见 {@link UsingAttackModifierHook}.
 * @param step     连段的第几下, 从 0 开始
 * @param move     这一招, 来自武器招式文件的 using_attack.moves
 * @param usedHand 正在使用物品 (举盾) 的手
 * @param target   准星指着、在攻击距离内的实体, 挥空时为 null
 */
public record UsingAttackContext(int step, WeaponMove move, InteractionHand usedHand, @Nullable Entity target) {
    /** 是否打中了实体 */
    public boolean hit() {
        return target != null;
    }
}
