package net.qiuyu.tinkersmastermind.combat;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import net.minecraft.util.GsonHelper;

import javax.annotation.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * 一把武器的全部招式: 每种输入对应一个招式序列, 连段时依次取下一招, 到头后从第一招重新开始.
 * <p>
 * 招式文件放在 {@code data/<武器命名空间>/weapon_moves/<武器路径>.json}, 文件 id 就是武器的物品 id,
 * 例如 {@code data/tconstruct/weapon_moves/sword.json} 对应 {@code tconstruct:sword}. 格式:
 * <pre>{@code
 * {
 *   "combo_grace": 0.5,          // 可选, 连段宽限: 窗口 = 一次攻击冷却 × (1 + combo_grace), 默认 0.5
 *   "sprint_in_air": false,      // 可选, 疾跑跳起、下落时攻击出冲刺招 (原版规则, 疾跑不算暴击), 默认 false: 先出跳劈 (见 ActionInputs)
 *   "offhand_dual_wield": false, // 可选, 副手招只在副手拿着能双持的武器时出 (见 DualWield), 默认 false: 副手拿着任何东西都出
 *   "moves": {
 *     "light": [ {招式}, {招式} ],                       // 必填, 左键 (第二项起就是"两次左键")
 *     "sprint": { "full_charge": true, "moves": [ {招式} ] }, // 也可以写成对象, 覆盖是否要求满蓄力
 *     "jump": [ {招式} ],                                // 暴击条件下攻击, 默认也要求满蓄力
 *     "offhand": [ {招式} ]
 *   },
 *   "using_attack": { ... }      // 可选, 使用物品 (举盾) 期间的左键, 格式见 UsingAttackConfig
 * }
 * }</pre>
 * 招式的格式见 {@link WeaponMove#fromJson}. 没写的输入按左键处理. 长按蓄力的特殊技是词条, 见 {@link ChargeAttackModule}.
 */
public final class WeaponMoveSet {
    /** 默认连段宽限, 占一次攻击冷却的比例 */
    public static final float DEFAULT_COMBO_GRACE = 0.5f;

    /** 一种输入的招式序列 */
    private record Entry(List<WeaponMove> moves, boolean fullCharge) {}

    private final Map<InputType, Entry> entries;
    private final float comboGrace;
    private final boolean sprintInAir;
    private final boolean offhandDualWield;
    @Nullable
    private final UsingAttackConfig usingAttack;

    private WeaponMoveSet(Map<InputType, Entry> entries, float comboGrace, boolean sprintInAir, boolean offhandDualWield, @Nullable UsingAttackConfig usingAttack) {
        this.entries = entries;
        this.comboGrace = comboGrace;
        this.sprintInAir = sprintInAir;
        this.offhandDualWield = offhandDualWield;
        this.usingAttack = usingAttack;
    }

    /** 副手招是否只在副手拿着能双持的武器时出 (见 {@link DualWield}); 否则副手拿着任何东西都出 */
    public boolean offhandDualWield() {
        return offhandDualWield;
    }

    /** 疾跑中下落时攻击是否出冲刺招 (有专门的下落冲刺招式的武器才写); 否则先出跳劈 */
    public boolean sprintInAir() {
        return sprintInAir;
    }

    /** 使用物品期间的左键, 没配时为 null */
    @Nullable
    public UsingAttackConfig usingAttack() {
        return usingAttack;
    }

    /** 是否为这种输入配了招式 (左键总是有) */
    public boolean has(InputType input) {
        return entries.containsKey(input);
    }

    /** 这种输入的招式序列长度, 没配时按左键算 */
    public int length(InputType input) {
        return entry(input).moves.size();
    }

    /** 这种输入连段第 step 下的招式, step 超出序列长度时循环; 没配这种输入时按左键算 */
    public WeaponMove get(InputType input, int step) {
        List<WeaponMove> moves = entry(input).moves;
        return moves.get(Math.floorMod(step, moves.size()));
    }

    /** 这种输入是否要求攻击冷却超过 90% */
    public boolean requiresFullCharge(InputType input) {
        Entry entry = entries.get(input);
        return entry != null ? entry.fullCharge : input.defaultFullCharge();
    }

    /** 连段宽限, 占一次攻击冷却的比例 */
    public float comboGrace() {
        return comboGrace;
    }

    /** 拿着这把武器从较高处下落时是否举起武器: 跳劈的招式有举刀版本 (劈) */
    public boolean raisesWhenFalling() {
        Entry jump = entries.get(InputType.JUMP);
        return jump != null && jump.moves.get(0).raisedAnimation() != null;
    }

    private Entry entry(InputType input) {
        Entry entry = entries.get(input);
        return entry != null ? entry : entries.get(InputType.LIGHT);
    }

    /** 读取招式文件, 格式见类说明 */
    public static WeaponMoveSet fromJson(JsonObject json) {
        float grace = GsonHelper.getAsFloat(json, "combo_grace", DEFAULT_COMBO_GRACE);
        if (grace < 0) {
            throw new JsonSyntaxException("combo_grace must not be negative, got " + grace);
        }
        JsonObject moves = GsonHelper.getAsJsonObject(json, "moves");
        for (String key : moves.keySet()) {
            if (InputType.byKey(key) == null) {
                throw new JsonSyntaxException("Unknown input '" + key + "' in moves");
            }
        }
        Map<InputType, Entry> entries = new EnumMap<>(InputType.class);
        for (InputType input : InputType.values()) {
            if (moves.has(input.key())) {
                entries.put(input, readEntry(moves.get(input.key()), input));
            }
        }
        if (!entries.containsKey(InputType.LIGHT)) {
            throw new JsonSyntaxException("moves.light is required");
        }
        if (json.has("charge")) {
            throw new JsonSyntaxException("charge is no longer read from weapon moves, use the tinkersmastermind:charge_attack modifier module");
        }
        UsingAttackConfig usingAttack = json.has("using_attack") ? UsingAttackConfig.fromJson(GsonHelper.getAsJsonObject(json, "using_attack")) : null;
        return new WeaponMoveSet(entries, grace, GsonHelper.getAsBoolean(json, "sprint_in_air", false),
            GsonHelper.getAsBoolean(json, "offhand_dual_wield", false), usingAttack);
    }

    private static Entry readEntry(JsonElement element, InputType input) {
        String name = "moves." + input.key();
        JsonArray array;
        boolean fullCharge = input.defaultFullCharge();
        if (element.isJsonArray()) {
            array = element.getAsJsonArray();
        } else {
            JsonObject object = GsonHelper.convertToJsonObject(element, name);
            array = GsonHelper.getAsJsonArray(object, "moves");
            fullCharge = GsonHelper.getAsBoolean(object, "full_charge", fullCharge);
        }
        List<WeaponMove> list = new ArrayList<>();
        for (JsonElement move : array) {
            list.add(WeaponMove.fromJson(GsonHelper.convertToJsonObject(move, name + "[]")));
        }
        if (list.isEmpty()) {
            throw new JsonSyntaxException(name + " must not be empty");
        }
        return new Entry(List.copyOf(list), fullCharge);
    }
}
