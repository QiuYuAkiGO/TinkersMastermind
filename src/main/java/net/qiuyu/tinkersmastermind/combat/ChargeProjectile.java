package net.qiuyu.tinkersmastermind.combat;

import slimeknights.mantle.data.loadable.primitive.BooleanLoadable;
import slimeknights.mantle.data.loadable.primitive.FloatLoadable;
import slimeknights.mantle.data.loadable.record.RecordLoadable;

/**
 * 蓄力攻击松开时放出的剑气 (词条模块 {@code tinkersmastermind:charge_attack} 的 {@code "projectile"}), 写了就不再打准星对着的目标,
 * 改为放出一道竖着的剑气沿水平朝向往前飞, 碰到敌人才造成伤害 (伤害、暴击、打中效果和不放剑气时打出的那一下一样), 撞到方块就散.
 * 服务端的判定见 {@link SwordQi}, 画面是粒子 {@code tinkersmastermind:sword_qi}.
 * <pre>{@code
 * "projectile": {
 *   "range": 16.0,         // 飞多远 (格), 从玩家身前算起
 *   "speed": 1.6,          // 每 tick 飞多远 (格)
 *   "pierce": true,        // 可选, 穿过敌人继续飞 (每个敌人只打一次), 默认 true; false 时打中第一个敌人就散
 *   "require_full": false  // 可选, 蓄满才放剑气, 默认 false; 没蓄满松开时不放, 改为像没配剑气一样打准星对着的目标 (往前砍一下),
 *                          // 这一下算普通攻击 (储气按普通攻击攒), 不扣 qi_cost
 * }
 * }</pre>
 */
public record ChargeProjectile(float range, float speed, boolean pierce, boolean requireFull) {
    public static final RecordLoadable<ChargeProjectile> LOADER = RecordLoadable.create(
        FloatLoadable.range(1, 64).requiredField("range", ChargeProjectile::range),
        FloatLoadable.range(0.2f, 4).requiredField("speed", ChargeProjectile::speed),
        BooleanLoadable.INSTANCE.defaultField("pierce", true, ChargeProjectile::pierce),
        BooleanLoadable.INSTANCE.defaultField("require_full", false, ChargeProjectile::requireFull),
        ChargeProjectile::new);
}
