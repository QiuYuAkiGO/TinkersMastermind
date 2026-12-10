package net.qiuyu.tinkersmastermind.combat;

import slimeknights.mantle.data.loadable.primitive.BooleanLoadable;
import slimeknights.mantle.data.loadable.primitive.FloatLoadable;
import slimeknights.mantle.data.loadable.record.RecordLoadable;

/**
 * 蓄力攻击松开时的范围 (词条模块 {@code tinkersmastermind:charge_attack} 的 {@code "area"}), 写了就打范围内的所有敌人, 不再只打准星对着的目标.
 * 范围是以玩家脚下为中心、按水平朝向摆的椭圆, 向前 reach 格、向左右各 side 格; 只打身前 angle 度的扇面 (默认 180 即前方半个), 或者前后都打 (转一圈).
 * 目标按身体的半宽放宽, 贴身 (1 格内) 的不论方向都算. 找目标见 {@link AreaTargets#find(net.minecraft.world.entity.player.Player, ChargeArea, java.util.function.Predicate)}.
 * <pre>{@code
 * "area": {
 *   "reach": 4.0,       // 向前打多远 (格); 前后都打时也是向后打多远
 *   "side": 2.0,        // 可选, 向左右各打多远 (格), 默认同 reach (圆形)
 *   "around": false,    // 可选, true 时前后都打 (整个椭圆, 转一圈), 默认 false 只打身前 angle 度
 *   "angle": 180,       // 可选, 不转一圈时打身前多少度 (以面朝方向为中线, 左右各一半), 默认 180 即前方半个椭圆
 *   "dash": 0,          // 可选, 松开时先向面朝方向冲这么远 (格) 再打, 范围按冲完的位置和松开时的朝向算; 前面有敌人时冲到它跟前就停, 默认 0 不冲
 *   "knockback": 0,     // 可选, 把目标从玩家这里向外推开的力度 (取代武器本身的击退, 按蓄力值在一半到全额之间);
 *                       // 负数为往玩家这里拉, -1 大约拉到身前 1 格多 (按距离算力度, 越远拉得越用力); 默认 0 用武器本身的击退 (朝玩家面朝的方向)
 *   "blade_trail": false // 可选, true 时沿着挥砍的路线再画一道刀光, 默认 false 只有剑风
 * }
 * }</pre>
 * 松开时画一道剑风 (一整道弧, 盖住范围), 见 {@link SlashEffects}. 蓄力攻击的伤害倍率为 0 时只拉 / 推, 不攻击, 也不画剑风.
 * 冲刺由客户端做 (玩家的移动本来就由客户端决定), 服务端等冲完 ({@link #DASH_TICKS} tick 后) 在玩家那时的位置打, 见 ActionDispatcher.
 * @param side 向左右各打多远, 读进来时没写 (0) 就等于 reach
 */
public record ChargeArea(float reach, float side, boolean around, float angle, float dash, float knockback, boolean bladeTrail) {
    /** 冲刺用多少 tick (匀速), 3 格时每 tick 0.75 格 */
    public static final int DASH_TICKS = 4;

    public static final RecordLoadable<ChargeArea> LOADER = RecordLoadable.create(
        FloatLoadable.min(0.5f).requiredField("reach", ChargeArea::reach),
        FloatLoadable.FROM_ZERO.defaultField("side", 0f, ChargeArea::side),
        BooleanLoadable.INSTANCE.defaultField("around", false, ChargeArea::around),
        FloatLoadable.range(1, 360).defaultField("angle", 180f, ChargeArea::angle),
        FloatLoadable.range(0, 8).defaultField("dash", 0f, ChargeArea::dash),
        FloatLoadable.ANY.defaultField("knockback", 0f, ChargeArea::knockback),
        BooleanLoadable.INSTANCE.defaultField("blade_trail", false, ChargeArea::bladeTrail),
        ChargeArea::new);

    public ChargeArea {
        if (side <= 0) {
            side = reach;
        }
        if (around) {
            angle = 360;
        }
    }

    /** 范围是一整圈 (转一圈, 或者 angle 写了 360) */
    public boolean fullCircle() {
        return angle >= 360;
    }
}
