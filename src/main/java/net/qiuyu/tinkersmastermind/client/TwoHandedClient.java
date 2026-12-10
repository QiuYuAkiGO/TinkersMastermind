package net.qiuyu.tinkersmastermind.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.qiuyu.tinkersmastermind.TinkersMastermind;
import net.qiuyu.tinkersmastermind.combat.TwoHanded;

import javax.annotation.Nullable;

/**
 * 双手武器的客户端部分 (见 {@link TwoHanded}): 按右键时不轮到副手, 副手的物品第一、第三人称都不显示.
 * 主手的拿法照原版 (单手拿, 招式动作照常).
 */
@Mod.EventBusSubscriber(modid = TinkersMastermind.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class TwoHandedClient {
    /** 渲染这个玩家期间从副手拿下来的物品, 渲染完放回; 没有时为 null */
    @Nullable
    private static Player hiddenFor;
    private static ItemStack hidden = ItemStack.EMPTY;

    private TwoHandedClient() {}

    /** 右键先试主手再试副手: 主手拿着双手武器时到副手就停, 不发包也不挥手 */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onClickInput(InputEvent.InteractionKeyMappingTriggered event) {
        Player player = Minecraft.getInstance().player;
        if (event.isUseItem() && event.getHand() == InteractionHand.OFF_HAND && player != null && TwoHanded.blocksOffhand(player)) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    /** 第一人称不画副手 */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRenderHand(RenderHandEvent event) {
        Player player = Minecraft.getInstance().player;
        if (event.getHand() == InteractionHand.OFF_HAND && player != null && TwoHanded.blocksOffhand(player)) {
            event.setCanceled(true);
        }
    }

    /**
     * 第三人称: 渲染这个玩家期间把副手的物品拿下来 (只动客户端这边的物品栏, 渲染完马上放回), 手里的物品层就不画它;
     * 原版按副手物品摆的手臂姿势 (已在这之前算好) 也改回空手. 最低优先级: 被其他模组取消的渲染不会收到, 也就不用放回
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRenderPlayerPre(RenderPlayerEvent.Pre event) {
        restore();
        Player player = event.getEntity();
        if (!TwoHanded.blocksOffhand(player)) {
            return;
        }
        PlayerModel<AbstractClientPlayer> model = event.getRenderer().getModel();
        if (player.getMainArm() == HumanoidArm.RIGHT) {
            model.leftArmPose = HumanoidModel.ArmPose.EMPTY;
        } else {
            model.rightArmPose = HumanoidModel.ArmPose.EMPTY;
        }
        ItemStack offhand = player.getOffhandItem();
        if (!offhand.isEmpty()) {
            hiddenFor = player;
            hidden = offhand;
            player.getInventory().offhand.set(0, ItemStack.EMPTY);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onRenderPlayerPost(RenderPlayerEvent.Post event) {
        restore();
    }

    /** 渲染中途出错没走到 Post 时, 下一 tick 开始前放回 */
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            restore();
        }
    }

    private static void restore() {
        if (hiddenFor != null) {
            if (hiddenFor.getInventory().offhand.get(0).isEmpty()) {
                hiddenFor.getInventory().offhand.set(0, hidden);
            }
            hiddenFor = null;
            hidden = ItemStack.EMPTY;
        }
    }
}
