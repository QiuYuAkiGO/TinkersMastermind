package net.qiuyu.tinkersmastermind.combat;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingUseTotemEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.qiuyu.tinkersmastermind.TinkersMastermind;
import net.qiuyu.tinkersmastermind.register.ModTags;

/**
 * 双手武器 (物品标签 tinkersmastermind:two_handed, 板斧和长戟): 拿在主手时两只手都握着它, 副手被占用.
 * <ul>
 *   <li>副手不能用: 副手的右键 (使用物品、对方块、对实体) 一律拦下, 两端都拦; 换到双手武器时正在用的副手物品 (举盾、吃东西) 停下.
 *       客户端在按下右键时就拦下副手, 不发包也不挥手, 见 client.TwoHandedClient.</li>
 *   <li>副手的不死图腾也不起作用 (主手的照常).</li>
 *   <li>副手的物品不显示, 见 client.TwoHandedClient. 主手的拿法照原版.</li>
 * </ul>
 * 生物 (如捡起了板斧的僵尸) 也一样.
 */
@Mod.EventBusSubscriber(modid = TinkersMastermind.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class TwoHanded {
    private TwoHanded() {}

    public static boolean is(ItemStack stack) {
        return stack.is(ModTags.Items.TWO_HANDED);
    }

    /** 副手被占用: 主手拿着双手武器 */
    public static boolean blocksOffhand(LivingEntity entity) {
        return is(entity.getMainHandItem());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        blockOffhand(event);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        blockOffhand(event);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        blockOffhand(event);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        blockOffhand(event);
    }

    private static void blockOffhand(PlayerInteractEvent event) {
        if (event.getHand() == InteractionHand.OFF_HAND && blocksOffhand(event.getEntity())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }

    /** 副手的不死图腾不起作用; 原版先看主手再看副手, 主手拿着双手武器时主手不可能是图腾 */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onUseTotem(LivingUseTotemEvent event) {
        if (event.getHandHolding() == InteractionHand.OFF_HAND && blocksOffhand(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    /** 用着副手的物品换到了双手武器: 停下 (不算松开, 弓不会射出去) */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player.isUsingItem() && event.player.getUsedItemHand() == InteractionHand.OFF_HAND
            && blocksOffhand(event.player)) {
            event.player.stopUsingItem();
        }
    }
}
