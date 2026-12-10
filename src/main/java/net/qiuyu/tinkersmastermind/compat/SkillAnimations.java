package net.qiuyu.tinkersmastermind.compat;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.network.NetworkEvent;
import net.qiuyu.tinkersmastermind.TinkersMastermind;
import net.qiuyu.tinkersmastermind.combat.ChargeAttackModule;
import net.qiuyu.tinkersmastermind.combat.StanceModule;
import net.qiuyu.tinkersmastermind.register.ModNetwork;
import slimeknights.mantle.network.packet.IThreadsafePacket;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.modifiers.hook.interaction.GeneralInteractionModifierHook;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

import javax.annotation.Nullable;
import java.util.Map;

/**
 * 派生技第三人称动作的统一入口. 武器普通攻击的招式见 {@link net.qiuyu.tinkersmastermind.combat.WeaponMoves}.
 * <p>
 * 本类不引用 playerAnimator 的任何类, 服务端以及没装 playerAnimator 的客户端都能安全加载.
 * 真正播放动作的是 {@link PlayerAnimatorCompat}, 只有检测到 playerAnimator 时才会加载它.
 * <ul>
 *   <li>服务端触发的动作: 派生技生效时调用 {@link #play}, 发包给周围玩家和自己, 播放方式见 {@link Mode}.</li>
 *   <li>使用中动作 (如蓄力举锤): 客户端每 tick 通过 {@link #getUsingAnimation} 根据玩家的使用状态自行切换, 不需要发包.</li>
 * </ul>
 * 动作文件放在 {@code assets/tinkersmastermind/player_animation/}, 按右手持握制作, 左手持握时自动镜像.
 */
public final class SkillAnimations {
    public static final String PLAYER_ANIMATOR = "playeranimator";

    /** 锤击: 蓄力时把锤子举到脑后 (循环) */
    public static final ResourceLocation SMASH_CHARGE = id("smash_charge");
    /** 锤击: 松手后弯腰砸下 */
    public static final ResourceLocation SMASH_SLAM = id("smash_slam");
    /** 跳斩专属: 起跳后把劈刀举得比普通下落举刀更高, 保持到落地 */
    public static final ResourceLocation LEAP_SLASH_RAISE = id("leap_slash_raise");

    /** 服务端触发的动作的播放方式 */
    public enum Mode {
        /** 播放一次, 播完自然回到原版姿势 */
        ONCE,
        /** 保持到玩家落地, 落地后自然放下; 期间攻击会从头顶劈下 (暴击是劈的武器) */
        UNTIL_LANDING
    }

    /** 锤击强化 */
    public static final ModifierId SMASH = new ModifierId(TinkersMastermind.MOD_ID, "smash");

    /** 使用中的派生技 -> 对应的循环动作, 新派生技的蓄力动作在这里登记 */
    private static final Map<ModifierId, ResourceLocation> USING_ANIMATIONS = Map.of(
        SMASH, SMASH_CHARGE
    );

    private SkillAnimations() {}

    private static ResourceLocation id(String name) {
        return new ResourceLocation(TinkersMastermind.MOD_ID, name);
    }

    /** 是否加载了 playerAnimator */
    public static boolean isAvailable() {
        return ModList.get().isLoaded(PLAYER_ANIMATOR);
    }

    /** 是否处于腾空状态: 不在地面, 也不在攀爬、水中、骑乘或鞘翅滑翔 */
    public static boolean isAirborne(LivingEntity entity) {
        return !entity.onGround() && !entity.onClimbable() && !entity.isInWater() && !entity.isPassenger() && !entity.isFallFlying();
    }

    /** 服务端调用: 让正在使用物品的玩家播放一次动作, 按使用中的手决定是否镜像 */
    public static void play(Player player, ResourceLocation animation) {
        play(player, animation, player.getUsedItemHand(), Mode.ONCE);
    }

    /**
     * 服务端调用: 让玩家播放动作, 周围玩家和自己都会看到. 客户端没装 playerAnimator 时会忽略这个包.
     * @param hand  持握武器的手, 决定是否镜像
     * @param mode  播放方式
     */
    public static void play(Player player, ResourceLocation animation, InteractionHand hand, Mode mode) {
        if (!player.level().isClientSide) {
            ModNetwork.get().sendToTrackingAndSelf(new PlayPacket(player.getId(), animation, isLeftArm(player, hand), mode), player);
        }
    }

    /** 用哪只手持握会落到左臂上, 此时动作需要镜像 */
    public static boolean isLeftArm(LivingEntity entity, InteractionHand hand) {
        return (entity.getMainArm() == HumanoidArm.LEFT) == (hand == InteractionHand.MAIN_HAND);
    }

    /** 实体正在使用的派生技对应的循环动作 (右键蓄力攻击用词条里写的动作), 不在使用或没有登记动作时返回 null */
    @Nullable
    public static ResourceLocation getUsingAnimation(LivingEntity entity) {
        ChargeAttackModule charge = ChargeAttackModule.findUsing(entity);
        if (charge != null) {
            return charge.animation(entity);
        }
        StanceModule stance = StanceModule.findUsing(entity);
        if (stance != null) {
            return stance.animation();
        }
        ModifierId active = getUsingModifier(entity);
        return active == null ? null : USING_ANIMATIONS.get(active);
    }

    /** 实体正在使用的匠魂工具上, 发起这次使用的强化; 不在使用匠魂工具时返回 null */
    @Nullable
    public static ModifierId getUsingModifier(LivingEntity entity) {
        if (!entity.isUsingItem()) {
            return null;
        }
        ItemStack stack = entity.getUseItem();
        if (!stack.is(TinkerTags.Items.MODIFIABLE)) {
            return null;
        }
        ModifierEntry active = GeneralInteractionModifierHook.getActiveModifier(ToolStack.from(stack));
        return active == null ? null : active.getId();
    }

    /** 服务端 -> 客户端: 让某个玩家播放一次派生技动作 */
    public record PlayPacket(int entityId, ResourceLocation animation, boolean mirrored, Mode mode) implements IThreadsafePacket {
        public PlayPacket(FriendlyByteBuf buffer) {
            this(buffer.readVarInt(), buffer.readResourceLocation(), buffer.readBoolean(), buffer.readEnum(Mode.class));
        }

        @Override
        public void encode(FriendlyByteBuf buffer) {
            buffer.writeVarInt(entityId);
            buffer.writeResourceLocation(animation);
            buffer.writeBoolean(mirrored);
            buffer.writeEnum(mode);
        }

        @Override
        public void handleThreadsafe(NetworkEvent.Context context) {
            // 只有装了 playerAnimator 的客户端才会加载 PlayerAnimatorCompat
            if (FMLEnvironment.dist == Dist.CLIENT && isAvailable()) {
                PlayerAnimatorCompat.play(entityId, animation, mirrored, mode);
            }
        }
    }
}
