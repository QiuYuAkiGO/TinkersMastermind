package net.qiuyu.tinkersmastermind.combat;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.qiuyu.tinkersmastermind.TinkersMastermind;
import net.qiuyu.tinkersmastermind.register.ModEffects;

/**
 * 踉跄 ({@link ModEffects#STAGGER}) 的限制, 两端都判断 (自己身上的效果会同步给自己的客户端):
 * <ul>
 *   <li>不能用物品: 右键用物品、对着方块用物品 (放方块等) 都取消; 开门、开箱子这类方块本身的交互、和生物的交互不管.
 *       怪物也不能开始用物品 (拉弓、举盾、喝药水).</li>
 *   <li>挨上踉跄时正在用的物品 (举着的盾、拉着的弓、长按右键的蓄力、架势) 直接放下, 不算松开, 长按右键的蓄力按取消处理.</li>
 *   <li>不能用武器的特殊技: 长按左键的蓄力开始不了, 蓄力中挨上就取消 ({@link ChargeAttackModule#canContinue});
 *       连段分支 (剑花、敲山震虎、顺势突刺) 不换招, 按招式文件的招式出 ({@link ActionInputs#selectMove}).
 *       右键的特殊技 (长按右键蓄力、架势、右键后撤步) 和举盾攻击已经被上一条拦住; 潜行跳跃的后撤步在
 *       {@link net.qiuyu.tinkersmastermind.client.BackstepClient#tryStep} 里拦.</li>
 * </ul>
 * 普通攻击、移动不受影响. 招式文件里写了 {@code "stagger": tick} 的招式打中时给目标踉跄; 被盾挡下时只有这一下破了盾才给.
 */
@Mod.EventBusSubscriber(modid = TinkersMastermind.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class Stagger {
    private Stagger() {}

    public static boolean isStaggered(LivingEntity entity) {
        return entity.hasEffect(ModEffects.STAGGER.get());
    }

    /** 给目标踉跄 ticks tick; 已经踉跄时按更长的算 (原版效果的规则) */
    public static void apply(LivingEntity target, int ticks) {
        if (ticks > 0 && !target.level().isClientSide) {
            target.addEffect(new MobEffectInstance(ModEffects.STAGGER.get(), ticks, 0, false, true, true));
        }
    }

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (isStaggered(event.getEntity())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (isStaggered(event.getEntity())) {
            event.setUseItem(Event.Result.DENY);
        }
    }

    @SubscribeEvent
    public static void onUseItemStart(LivingEntityUseItemEvent.Start event) {
        if (isStaggered(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.isUsingItem() && isStaggered(entity)) {
            entity.stopUsingItem();
        }
    }
}
