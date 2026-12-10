package net.qiuyu.tinkersmastermind.combat;

import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import slimeknights.mantle.util.OffhandCooldownTracker;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.tools.helper.ToolAttackUtil;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.ToolStats;
import slimeknights.tconstruct.tools.modifiers.ability.tool.OffhandAttackModifier;

/**
 * 双持: 副手的武器跟着主手一起打 (招式写了 {@code "dual_strike": true}, 例如双持匕首的副手招).
 * 副手的武器要能用匠魂的副手攻击 (匕首自带, 其他匠魂工具可以加双持强化), 攻击间隔也用匠魂的副手攻击间隔, 和右键的副手攻击共用.
 */
public final class DualWield {
    private DualWield() {}

    /** 副手拿着能双持的匠魂武器: 有匠魂的副手攻击, 没坏 */
    public static boolean canStrike(ItemStack offhand) {
        if (!offhand.is(TinkerTags.Items.MODIFIABLE)) {
            return false;
        }
        ToolStack tool = ToolStack.from(offhand);
        return ToolAttackUtil.canPerformAttack(tool) && tool.getVolatileData().getBoolean(OffhandAttackModifier.DUEL_WIELDING);
    }

    /** 副手的武器进入攻击间隔, 按它自己的攻速算 (和匠魂的副手攻击一样). 两端各自调用 */
    public static void resetCooldown(Player player) {
        ItemStack offhand = player.getOffhandItem();
        if (!canStrike(offhand)) {
            return;
        }
        ToolStack tool = ToolStack.from(offhand);
        float speed = ToolAttackUtil.getToolAttribute(tool, player, Attributes.ATTACK_SPEED, tool.getStats().get(ToolStats.ATTACK_SPEED) - 4f);
        OffhandCooldownTracker.applyCooldown(player, speed, 20);
    }
}
