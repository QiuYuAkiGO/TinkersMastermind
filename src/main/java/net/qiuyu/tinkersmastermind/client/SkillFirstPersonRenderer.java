package net.qiuyu.tinkersmastermind.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.qiuyu.tinkersmastermind.TinkersMastermind;
import net.qiuyu.tinkersmastermind.compat.SkillAnimations;
import slimeknights.tconstruct.library.modifiers.hook.interaction.GeneralInteractionModifierHook;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * 派生技的第一人称持握姿势, 不依赖 playerAnimator.
 * <p>
 * 锤击用的是三叉戟的使用姿势 (第三人称单手举起, 副手不受影响), 但三叉戟的第一人称变换会把锤子竖在视野中间.
 * 这里在锤击蓄力时接管持锤手的第一人称渲染: 从原版正常持握出发, 把锤子向上、向外抬起并向后倾, 蓄满后轻微颤动.
 */
@Mod.EventBusSubscriber(modid = TinkersMastermind.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class SkillFirstPersonRenderer {
    /** 后拉幅度: 1 为完整后拉, 0 则与原版正常持握完全相同 */
    private static final float PULL_BACK = 1.0f;
    /** 从正常持握拉到后拉姿势所需的时间 (tick) */
    private static final float WINDUP_TICKS = 8f;
    /** 后拉时手的位移: 向外, 向上, 向后 (靠近镜头) */
    private static final float MOVE_OUT = 0.10f;
    private static final float MOVE_UP = 0.15f;
    private static final float MOVE_BACK = 0.08f;
    /** 后拉时锤头向后 (朝镜头) 和向外倾斜的角度 */
    private static final float TILT_BACK = 30f;
    private static final float TILT_OUT = 20f;
    /** 蓄满后颤动的幅度 */
    private static final float SHAKE = 0.006f;

    private SkillFirstPersonRenderer() {}

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || player.getUsedItemHand() != event.getHand() || !SkillAnimations.SMASH.equals(SkillAnimations.getUsingModifier(player))) {
            return;
        }
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) {
            return;
        }
        event.setCanceled(true);

        HumanoidArm arm = event.getHand() == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        boolean right = arm == HumanoidArm.RIGHT;
        int side = right ? 1 : -1;
        float used = player.getTicksUsingItem() + event.getPartialTick();
        float progress = Mth.clamp(used / WINDUP_TICKS, 0, 1);
        float windup = (1 - (1 - progress) * (1 - progress)) * PULL_BACK;
        float charge = GeneralInteractionModifierHook.getToolCharge(ToolStack.from(stack), used);

        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        // 与原版正常持握相同的基础位置 (ItemInHandRenderer#applyItemArmTransform)
        pose.translate(side * 0.56f, -0.52f + event.getEquipProgress() * -0.6f, -0.72f);
        // 向外上方抬起, 锤头向后、向外倾
        pose.translate(side * MOVE_OUT * windup, MOVE_UP * windup, MOVE_BACK * windup);
        pose.mulPose(Axis.XP.rotationDegrees(TILT_BACK * windup));
        pose.mulPose(Axis.ZP.rotationDegrees(side * -TILT_OUT * windup));
        // 蓄满后颤动, 与原版拉弓相同的做法
        if (charge > 0.1f) {
            pose.translate(0, Mth.sin(used * 1.3f) * (charge - 0.1f) * SHAKE, 0);
        }
        minecraft.getEntityRenderDispatcher().getItemInHandRenderer().renderItem(player, stack,
            right ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND, !right,
            pose, event.getMultiBufferSource(), event.getPackedLight());
        pose.popPose();
    }
}
