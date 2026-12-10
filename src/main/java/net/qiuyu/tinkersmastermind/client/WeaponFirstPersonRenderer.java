package net.qiuyu.tinkersmastermind.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.qiuyu.tinkersmastermind.TinkersMastermind;
import net.qiuyu.tinkersmastermind.combat.WeaponMoves;
import net.qiuyu.tinkersmastermind.compat.PlayerAnimatorCompat;
import net.qiuyu.tinkersmastermind.compat.SkillAnimations;
import org.joml.Matrix4f;

/**
 * 武器动作的第一人称显示, 需要 playerAnimator.
 * <p>
 * 播放武器动作 (攻击、下落举刀、跳斩举刀) 时接管持武器那只手的第一人称渲染: 武器放在第三人称模型里实际所在的位置,
 * 从眼睛看过去, 挥动方向、刀身角度、握把都和第三人称一致. 动作淡入淡出时和原版持握平滑过渡, 另一只手保持原版;
 * 两只手都在动的动作 (双持同时打) 连副手的物品也接管.
 * 几何换算见 {@link FirstPersonRig}.
 */
@Mod.EventBusSubscriber(modid = TinkersMastermind.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class WeaponFirstPersonRenderer {
    private WeaponFirstPersonRenderer() {}

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        if (!SkillAnimations.isAvailable()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        ItemStack stack = event.getItemStack();
        // 招式按主手的武器查; 副手只在两只手都在动的动作里接管
        boolean offhand = event.getHand() == InteractionHand.OFF_HAND;
        if (player == null || stack.isEmpty() || WeaponMoves.get(true, player.getMainHandItem()) == null) {
            return;
        }
        FirstPersonRig.Pose pose = PlayerAnimatorCompat.firstPersonPose(player, event.getPartialTick(), offhand);
        if (pose == null) {
            return;
        }
        boolean left = pose.left();
        ItemDisplayContext thirdPerson = left ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        ItemDisplayContext firstPerson = left ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
        BakedModel model = minecraft.getItemRenderer().getModel(stack, player.level(), player, player.getId());

        // 原版持握 (按第三人称持握渲染时的等价变换) 和动作姿势之间按占比过渡
        Matrix4f vanilla = FirstPersonRig.vanilla(left, event.getEquipProgress(),
            display(model, firstPerson, left), display(model, thirdPerson, left));
        Matrix4f animated = FirstPersonRig.thirdPerson(pose, "slim".equals(player.getModelName()));
        FirstPersonRig.Transform transform = FirstPersonRig.blend(vanilla, animated, pose.weight());

        event.setCanceled(true);
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        poseStack.translate(transform.translation().x, transform.translation().y, transform.translation().z);
        poseStack.mulPose(transform.rotation());
        poseStack.scale(transform.scale().x, transform.scale().y, transform.scale().z);
        minecraft.getEntityRenderDispatcher().getItemInHandRenderer().renderItem(player, stack, thirdPerson, left,
            poseStack, event.getMultiBufferSource(), event.getPackedLight());
        poseStack.popPose();
    }

    /** 物品模型在这个展示方式下的变换, 和渲染时用的完全相同 (匠魂的大型工具等模型会自己处理) */
    private static Matrix4f display(BakedModel model, ItemDisplayContext context, boolean left) {
        PoseStack poseStack = new PoseStack();
        model.applyTransform(context, poseStack, left);
        return new Matrix4f(poseStack.last().pose());
    }
}
