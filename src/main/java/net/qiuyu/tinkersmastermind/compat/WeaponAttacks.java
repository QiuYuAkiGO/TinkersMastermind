package net.qiuyu.tinkersmastermind.compat;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.network.NetworkEvent;
import net.qiuyu.tinkersmastermind.TinkersMastermind;
import net.qiuyu.tinkersmastermind.register.ModNetwork;
import slimeknights.mantle.network.packet.IThreadsafePacket;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.WeakHashMap;

import static net.qiuyu.tinkersmastermind.compat.WeaponAttacks.Action.*;

/**
 * 匠魂武器 (包括匠魂杂物 Tinkers' Things 的武器) 普通攻击的第三人称动作: 每把武器的轻推、重推、暴击各对应一种动作.
 * <p>
 * 攻击类型只看攻击者发起攻击时的状态, 和被攻击的实体无关 (疾跑攻击毫无击退的铁傀儡也算重推), 挥空也算:
 * <ul>
 *   <li>重推: 攻击冷却超过 90% 且正在疾跑, 也就是原版疾跑攻击额外 +1 击退、播放强击退音效的条件.</li>
 *   <li>暴击: 攻击冷却超过 90%, 不在疾跑, 正在下落且不在地面、攀爬、水中、骑乘, 也没有失明, 也就是原版暴击的条件.</li>
 *   <li>轻推: 其他情况.</li>
 * </ul>
 * 攻击者的客户端判断攻击类型后立即播放, 再发给服务端转发给周围的玩家.
 * 本类不引用 playerAnimator, 服务端和没装 playerAnimator 的客户端都能加载; 播放见 {@link PlayerAnimatorCompat}.
 */
public final class WeaponAttacks {
    /** 攻击类型 */
    public enum AttackType { LIGHT, HEAVY, CRIT }

    /** 武器动作 */
    public enum Action {
        /** 左右侧砍 (斜): 连续攻击时右侧斜砍、左侧斜砍交替 */
        DIAGONAL_SLASHES,
        /** 单侧砍: 每次都从右上方砍下, 倾斜角度小, 接近劈 */
        DIAGONAL_SLASH,
        /** 左右侧砍 (横): 轻推重推都是侧砍的武器, 重推用横砍 */
        HORIZONTAL_SLASHES,
        /** 单侧砍 (横) */
        HORIZONTAL_SLASH,
        /** 刺 */
        THRUST,
        /** 挑 */
        FLICK,
        /** 推 */
        PUSH,
        /** 胸前水平抡过半圈 */
        SPIN,
        /** 胸前水平横扫半圈 */
        SPIN_SLASH,
        /** 劈: 和劈刀一样, 从较高处下落时举起武器, 举着时从头顶劈下, 没举时快速抬手劈出 */
        CHOP,
        /** 劈, 然后把武器前后转 360° 转回原位 (剑花) */
        CHOP_FLOURISH;

        /** 是否是劈, 拿着暴击是劈的武器从较高处下落时会举起武器 */
        public boolean isChop() {
            return this == CHOP || this == CHOP_FLOURISH;
        }
    }

    /** 一把武器的三种动作 */
    public record Actions(Action light, Action heavy, Action crit) {
        public Action get(AttackType type) {
            return switch (type) {
                case LIGHT -> light;
                case HEAVY -> heavy;
                case CRIT -> crit;
            };
        }
    }

    // 动作文件, 按右手持握制作, 左手持握时自动镜像
    /** 右侧斜砍: 从右上往左下 */
    public static final ResourceLocation SLASH_DIAGONAL_RIGHT = id("slash_diagonal_right");
    /** 左侧斜砍: 从左上往右下 */
    public static final ResourceLocation SLASH_DIAGONAL_LEFT = id("slash_diagonal_left");
    /** 单侧砍: 从右上方头顶稍微斜着砍下, 接近劈 */
    public static final ResourceLocation SLASH_STEEP = id("slash_steep");
    /** 右侧横砍: 从右往左 */
    public static final ResourceLocation SLASH_HORIZONTAL_RIGHT = id("slash_horizontal_right");
    /** 左侧横砍: 从左往右 */
    public static final ResourceLocation SLASH_HORIZONTAL_LEFT = id("slash_horizontal_left");
    public static final ResourceLocation THRUST_ANIMATION = id("thrust");
    public static final ResourceLocation FLICK_ANIMATION = id("flick");
    public static final ResourceLocation PUSH_ANIMATION = id("push");
    /** 胸前横扫半圈抡锤 */
    public static final ResourceLocation SPIN_ANIMATION = id("spin");
    /** 胸前横扫半圈 (镰刀) */
    public static final ResourceLocation SPIN_SLASH_ANIMATION = id("spin_slash");
    /** 劈: 从较高处下落时逐渐举起武器, 保持到落地 (客户端自行触发, 幅度随离地高度变化) */
    public static final ResourceLocation CHOP_FALL_RAISE = id("chop_fall_raise");
    /** 劈: 举着武器时从头顶劈下 */
    public static final ResourceLocation CHOP_STRIKE = id("chop_strike");
    /** 劈: 没举武器时快速抬手劈出 */
    public static final ResourceLocation CHOP_QUICK_STRIKE = id("chop_quick_strike");
    /** 劈 + 剑花, 剑花由代码完成 */
    public static final ResourceLocation CHOP_STRIKE_FLOURISH = id("chop_strike_flourish");
    public static final ResourceLocation CHOP_QUICK_STRIKE_FLOURISH = id("chop_quick_strike_flourish");

    /** 武器 -> 轻推、重推、暴击的动作, 设计见 武器动作.xlsx */
    private static final Map<ResourceLocation, Actions> WEAPONS = Map.ofEntries(
        weapon("tconstruct", "sword", DIAGONAL_SLASHES, THRUST, CHOP_FLOURISH),              // 剑
        weapon("tconstruct", "hand_axe", DIAGONAL_SLASHES, HORIZONTAL_SLASHES, CHOP_FLOURISH), // 斧
        weapon("tconstruct", "cleaver", DIAGONAL_SLASHES, THRUST, CHOP),                    // 劈刀
        weapon("tconstruct", "javelin", DIAGONAL_SLASHES, FLICK, THRUST),                   // 标枪
        weapon("tconstruct", "broad_axe", DIAGONAL_SLASH, HORIZONTAL_SLASH, CHOP),          // 板斧
        weapon("tconstruct", "vein_hammer", DIAGONAL_SLASH, PUSH, CHOP),                    // 矿脉锤
        weapon("tconstruct", "sledge_hammer", DIAGONAL_SLASH, SPIN, CHOP),                  // 大锤
        weapon("tconstruct", "excavator", DIAGONAL_SLASH, PUSH, CHOP),                      // 开掘铲
        weapon("tconstruct", "mattock", DIAGONAL_SLASHES, FLICK, CHOP_FLOURISH),            // 鹤嘴锄
        weapon("tconstruct", "pickadze", DIAGONAL_SLASHES, FLICK, CHOP_FLOURISH),           // 凿石锹
        weapon("tconstruct", "pickaxe", DIAGONAL_SLASHES, FLICK, CHOP_FLOURISH),            // 镐
        weapon("tconstruct", "kama", DIAGONAL_SLASHES, FLICK, SPIN_SLASH),                  // 短刃镰
        weapon("tconstruct", "scythe", DIAGONAL_SLASHES, FLICK, SPIN_SLASH),                // 镰刀
        weapon("tconstruct", "swasher", DIAGONAL_SLASHES, THRUST, CHOP),                    // 喷流刃
        weapon("tconstruct", "dagger", DIAGONAL_SLASHES, THRUST, CHOP_FLOURISH),            // 匕首
        weapon("tinkers_things", "halberd", DIAGONAL_SLASHES, FLICK, CHOP),                 // 戟 (匠魂杂物)
        weapon("tinkers_things", "shovel", DIAGONAL_SLASHES, HORIZONTAL_SLASH, CHOP_FLOURISH) // 锹 (匠魂杂物)
    );

    private WeaponAttacks() {}

    private static ResourceLocation id(String name) {
        return new ResourceLocation(TinkersMastermind.MOD_ID, name);
    }

    private static Map.Entry<ResourceLocation, Actions> weapon(String namespace, String path, Action light, Action heavy, Action crit) {
        return Map.entry(new ResourceLocation(namespace, path), new Actions(light, heavy, crit));
    }

    /** 武器的动作, 不是登记过的武器时返回 null (保持原版挥手) */
    @Nullable
    public static Actions get(ItemStack stack) {
        return stack.isEmpty() ? null : WEAPONS.get(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    /** 拿着这个武器从较高处下落时是否举起武器 (暴击是劈的武器) */
    public static boolean raisesWhenFalling(ItemStack stack) {
        Actions actions = get(stack);
        return actions != null && actions.crit().isChop();
    }

    /** 按攻击者发起攻击时的状态判断攻击类型, 必须在攻击冷却重置之前调用 */
    public static AttackType classify(Player player) {
        if (player.getAttackStrengthScale(0.5F) <= 0.9F) {
            return AttackType.LIGHT;
        }
        if (player.isSprinting()) {
            return AttackType.HEAVY;
        }
        boolean critical = player.fallDistance > 0 && !player.onGround() && !player.onClimbable() && !player.isInWater()
            && !player.hasEffect(MobEffects.BLINDNESS) && !player.isPassenger();
        return critical ? AttackType.CRIT : AttackType.LIGHT;
    }

    /** 客户端: 本地玩家攻击后发给服务端, 由服务端转发给周围玩家 */
    public static void sendAttack(AttackType type) {
        ModNetwork.get().sendToServer(new AttackPacket(type));
    }

    /** 每个玩家上次转发攻击动作的 tick, 每 tick 最多转发一次, 防止恶意刷包 */
    private static final Map<ServerPlayer, Integer> LAST_RELAY = new WeakHashMap<>();

    /** 客户端 -> 服务端: 本地玩家用登记过的武器攻击了一次 */
    public record AttackPacket(AttackType type) implements IThreadsafePacket {
        public AttackPacket(FriendlyByteBuf buffer) {
            this(buffer.readEnum(AttackType.class));
        }

        @Override
        public void encode(FriendlyByteBuf buffer) {
            buffer.writeEnum(type);
        }

        @Override
        public void handleThreadsafe(NetworkEvent.Context context) {
            ServerPlayer sender = context.getSender();
            if (sender == null || sender.isSpectator() || get(sender.getMainHandItem()) == null) {
                return;
            }
            Integer last = LAST_RELAY.put(sender, sender.tickCount);
            if (last == null || last != sender.tickCount) {
                // 攻击者自己已经播放过了, 只发给周围的玩家
                ModNetwork.get().sendToTracking(new PlayAttackPacket(sender.getId(), type), sender);
            }
        }
    }

    /** 服务端 -> 客户端: 某个玩家攻击了一次 */
    public record PlayAttackPacket(int entityId, AttackType type) implements IThreadsafePacket {
        public PlayAttackPacket(FriendlyByteBuf buffer) {
            this(buffer.readVarInt(), buffer.readEnum(AttackType.class));
        }

        @Override
        public void encode(FriendlyByteBuf buffer) {
            buffer.writeVarInt(entityId);
            buffer.writeEnum(type);
        }

        @Override
        public void handleThreadsafe(NetworkEvent.Context context) {
            // 只有装了 playerAnimator 的客户端才会加载 PlayerAnimatorCompat
            if (FMLEnvironment.dist == Dist.CLIENT && SkillAnimations.isAvailable()) {
                PlayerAnimatorCompat.attack(entityId, type);
            }
        }
    }
}
