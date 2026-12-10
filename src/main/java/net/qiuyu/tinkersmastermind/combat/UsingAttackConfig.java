package net.qiuyu.tinkersmastermind.combat;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * 使用物品期间的左键 (设计表里标枪的"盾戳": 长按右键举盾时有节奏地左键). 原版在玩家使用物品时会吞掉攻击键,
 * 这里由客户端抢先读走点击发给服务端, 服务端用主手武器打一下, 不打断格挡.
 * 玩法效果由实现使用中攻击钩子的词条完成, 见 {@link net.qiuyu.tinkersmastermind.combat.hook.UsingAttackModifierHook}.
 * <pre>{@code
 * "using_attack": {
 *   "using": "shield",          // 可选, 正在使用什么时可以攻击, 现在只支持 "shield": 副手的盾正在格挡. 默认 "shield"
 *   "prefer_shield": true,      // 可选, 副手拿着盾时, 主手武器的右键 (如标枪投掷) 改为举盾, 默认 false
 *   "full_charge": true,        // 可选, 是否要求攻击冷却超过 90% ("有节奏"的左键), 默认 true
 *   "moves": [ {招式} ]          // 必填, 招式序列, 连段窗口内依次取下一招, 格式见 WeaponMove
 * }
 * }</pre>
 * @param moves        招式序列
 * @param fullCharge   是否要求攻击冷却超过 90%
 * @param preferShield 副手拿着盾时, 主手武器的右键改为举盾
 */
public record UsingAttackConfig(List<WeaponMove> moves, boolean fullCharge, boolean preferShield) {
    /** 连段第 step 下的招式, 超出序列长度时循环 */
    public WeaponMove get(int step) {
        return moves.get(Math.floorMod(step, moves.size()));
    }

    /** 玩家现在是否处于可以这样攻击的使用状态: 正在用副手的盾格挡 */
    public boolean canAttack(Player player) {
        return player.isUsingItem() && player.getUsedItemHand() == InteractionHand.OFF_HAND && ActionInputs.isShield(player.getUseItem());
    }

    /** 读取招式文件里的 using_attack 对象, 格式见类说明 */
    public static UsingAttackConfig fromJson(JsonObject json) {
        String using = GsonHelper.getAsString(json, "using", "shield");
        if (!"shield".equals(using)) {
            throw new JsonSyntaxException("using_attack.using only supports \"shield\", got \"" + using + "\"");
        }
        boolean preferShield = GsonHelper.getAsBoolean(json, "prefer_shield", false);
        boolean fullCharge = GsonHelper.getAsBoolean(json, "full_charge", true);
        List<WeaponMove> moves = new ArrayList<>();
        for (JsonElement move : GsonHelper.getAsJsonArray(json, "moves")) {
            moves.add(WeaponMove.fromJson(GsonHelper.convertToJsonObject(move, "using_attack.moves[]")));
        }
        if (moves.isEmpty()) {
            throw new JsonSyntaxException("using_attack.moves must not be empty");
        }
        return new UsingAttackConfig(List.copyOf(moves), fullCharge, preferShield);
    }
}
