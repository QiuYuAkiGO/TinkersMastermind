package net.qiuyu.tinkersmastermind.combat;

/**
 * 一招的破盾等级: 打在举着的盾上时, 盾值按挡下的伤害乘上倍率扣掉 (见 {@link ShieldGuard}).
 * 招式文件里写成小写, 例如 {@code "shield_break": "high"}; 不写为 {@link #NONE}, 不扣盾值 (设计表里没写破盾的就是不破盾)
 */
public enum ShieldBreak {
    /** 不写时: 不破盾, 不扣盾值 */
    NONE(0f),
    /** 极少破盾 */
    MINIMAL(0.5f),
    /** 较少破盾、低破盾 */
    LOW(0.75f),
    /** 轻破盾 */
    LIGHT(1.25f),
    /** 有破盾 */
    MODERATE(1.5f),
    /** 高破盾 */
    HIGH(2f),
    /** 正常破盾: 不看盾值, 和原版斧头一样直接破盾 */
    BREAK(Float.POSITIVE_INFINITY);

    private final float multiplier;

    ShieldBreak(float multiplier) {
        this.multiplier = multiplier;
    }

    /** 扣盾值的倍率; 正常破盾为正无穷 */
    public float multiplier() {
        return multiplier;
    }
}
