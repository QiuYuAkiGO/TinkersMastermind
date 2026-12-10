package net.qiuyu.tinkersmastermind.combat;

import javax.annotation.Nullable;

/**
 * 武器攻击的输入类型, 对应 武器动作升级版.xlsx 的各列. 判定优先级见 {@link ActionInputs#classify}.
 * <p>
 * "两次左键" 不是单独的输入: 同一种输入在连段窗口内再次出招时, 取这种输入招式序列里的下一招, 见 {@link ActionState}.
 */
public enum InputType {
    /** 左键: 其他输入都不满足时 */
    LIGHT("light", false),
    /** 跳劈左键: 满足暴击条件时攻击 (下落中、不疾跑等), 默认要求攻击冷却超过 90%, 和暴击一致 */
    JUMP("jump", true),
    /** W+左键 / 冲刺: 疾跑时攻击, 默认要求攻击冷却超过 90% (原版疾跑攻击额外击退的条件) */
    SPRINT("sprint", true),
    /** 盾牌 / 副手 + 左键: 副手拿着东西时攻击 */
    OFFHAND("offhand", false);

    /** 招式文件里的键名 */
    private final String key;
    /** 招式文件没写 full_charge 时, 这种输入是否要求攻击冷却超过 90% */
    private final boolean defaultFullCharge;

    InputType(String key, boolean defaultFullCharge) {
        this.key = key;
        this.defaultFullCharge = defaultFullCharge;
    }

    public String key() {
        return key;
    }

    public boolean defaultFullCharge() {
        return defaultFullCharge;
    }

    /** 按招式文件里的键名查找, 找不到返回 null */
    @Nullable
    public static InputType byKey(String key) {
        for (InputType type : values()) {
            if (type.key.equals(key)) {
                return type;
            }
        }
        return null;
    }
}
