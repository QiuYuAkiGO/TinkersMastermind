package net.qiuyu.tinkersmastermind.combat.hook;

import net.minecraft.world.entity.Entity;
import net.qiuyu.tinkersmastermind.combat.ChargeAttackModule;
import net.qiuyu.tinkersmastermind.combat.WeaponMove;

import javax.annotation.Nullable;

/**
 * 一次松开蓄力的信息, 见 {@link ChargeModifierHook#onChargeRelease}.
 * @param chargeTicks 蓄力了多少 tick, 从按下算起
 * @param charge      蓄力值 (0~1), 见 {@link ChargeAttackModule#charge}
 * @param peak        是否在满值保持期间松开
 * @param config      这次蓄力的配置
 * @param release     松开时的一招: 动作和这次的伤害倍率
 * @param target      准星指着、在攻击距离内的实体, 没有时为 null (挥空); 配了范围的蓄力攻击总是 null, 打中的目标见 targets
 * @param targets     配了范围时范围内的目标数, 否则为 0
 */
public record ChargeContext(int chargeTicks, float charge, boolean peak, ChargeAttackModule config, WeaponMove release,
                            @Nullable Entity target, int targets) {
    /** 松开时是否打到了东西 */
    public boolean hit() {
        return target != null || targets > 0;
    }
}
