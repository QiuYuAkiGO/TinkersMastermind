package net.qiuyu.tinkersmastermind.tinkering.modifier.ranged;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.qiuyu.tinkersmastermind.TinkersMastermind;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.modifiers.hook.interaction.GeneralInteractionModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileLaunchModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ModifierNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

import javax.annotation.Nullable;

@Mod.EventBusSubscriber(modid = TinkersMastermind.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class ChargeModifier extends Modifier implements ProjectileHitModifierHook, ProjectileLaunchModifierHook {
  private static final ModifierId ID = new ModifierId(TinkersMastermind.MOD_ID, "charge");
  private static final ResourceLocation KEY_DRAWN = new ResourceLocation("tinkersmastermind", "charge_drawn");
  private static final ResourceLocation KEY_FULLY = new ResourceLocation("tinkersmastermind", "charge_full");
  /** 玩家持久化数据中记录上一刻超蓄力扣除后的氧气值, 用于抵消原版的氧气回复 */
  private static final String KEY_AIR = TinkersMastermind.MOD_ID + ":charge_air";
  /** 超蓄力达到一倍满蓄时间时的最大箭速加成 */
  private static final float MAX_VELOCITY_BONUS = 0.5f;

   @Override
   protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
     hookBuilder.addHook(this, ModifierHooks.PROJECTILE_LAUNCH, ModifierHooks.PROJECTILE_HIT);
   }

  /**
   * 获取弓已超出满蓄的刻数, 弓上没有储能或尚未蓄满时返回0
   * 满蓄时间取匠魂开始拉弓时按 DRAW_SPEED 计算并存入的 drawtime
   */
  private static int getOverchargeTicks(LivingEntity entity, ItemStack stack) {
    if (ModifierUtil.getModifierLevel(stack, ID) <= 0) {
      return 0;
    }
    int drawTime = ToolStack.from(stack).getPersistentData().getInt(GeneralInteractionModifierHook.KEY_DRAWTIME);
    if (drawTime <= 0) {
      return 0;
    }
    return Math.max(0, entity.getTicksUsingItem() - drawTime);
  }

  /**
   * 超蓄力时以每秒5点速度消耗玩家氧气
   */
  @SubscribeEvent
  public static void onUseItemTick(LivingEntityUseItemEvent.Tick event) {
    if (!(event.getEntity() instanceof Player player)) return;
    if (player.level().isClientSide) return; // 仅服务端执行扣氧

    CompoundTag playerData = player.getPersistentData();
    if (getOverchargeTicks(player, event.getItem()) <= 0) {
      playerData.remove(KEY_AIR);
      return;
    }

    // 原版在水外每tick回复4点氧气, 从上一刻设置的值继续扣以抵消回复
    // 上一刻的值低于0时说明正在溺水, 按0处理, 避免打断原版溺水伤害后的氧气重置
    int air = player.getAirSupply();
    if (playerData.contains(KEY_AIR, Tag.TAG_INT)) {
      air = Math.min(air, Math.max(playerData.getInt(KEY_AIR), 0));
    }
    // 每4tick减少1点氧气（约等于每秒5点）
    if (air > 0 && (player.tickCount & 3) == 0) {
      air--;
    }
    player.setAirSupply(air);
    playerData.putInt(KEY_AIR, air);
  }

  /**
   * 超蓄力过程中若遭受溺水伤害（窒息），则伤害翻倍
   */
  @SubscribeEvent
  public static void onLivingHurt(LivingHurtEvent event) {
    if (!(event.getEntity() instanceof Player player)) return;
    DamageSource source = event.getSource();
    if (!(source.is(DamageTypes.DROWN)
            || source.is(DamageTypes.IN_WALL)
            || source.is(DamageTypes.DRY_OUT))) return;
    if (!player.isUsingItem()) return;

    if (getOverchargeTicks(player, player.getUseItem()) > 0) {
      event.setAmount(event.getAmount() * 2.0F);
    }
  }

  @Override
  public void onProjectileLaunch(IToolStackView tool, ModifierEntry modifier, LivingEntity shooter, Projectile projectile, @Nullable AbstractArrow arrow, ModDataNBT persistentData, boolean primary) {
    // 松弦时射手仍处于使用状态, 可直接读取已蓄力刻数; 满蓄时间取匠魂存入的 drawtime
    int drawTime = tool.getPersistentData().getInt(GeneralInteractionModifierHook.KEY_DRAWTIME);
    if (drawTime <= 0) {
      return;
    }
    int drawn = shooter.getTicksUsingItem();
    boolean fully = drawn >= drawTime;

    // 超蓄力越久箭速越快, 超出一倍满蓄时间时达到上限
    if (drawn > drawTime) {
      float overcharge = Math.min((drawn - drawTime) / (float)drawTime, 1f);
      projectile.setDeltaMovement(projectile.getDeltaMovement().scale(1 + MAX_VELOCITY_BONUS * overcharge));
    }

    // 如果充分蓄力则增伤15%
    if (fully && arrow != null) {
      arrow.setBaseDamage(arrow.getBaseDamage() * 1.15);
    }
    // 未蓄满力则减少20%伤害
    if (!fully && arrow != null) {
      arrow.setBaseDamage(arrow.getBaseDamage() * 0.8);
    }

    // 持久化到本次弹射体，供后续事件读取
    persistentData.putInt(KEY_DRAWN, drawn);
    persistentData.putBoolean(KEY_FULLY, fully);
  }

  @Override
  public void onProjectileLaunch(IToolStackView tool, ModifierEntry modifier, LivingEntity shooter, ItemStack ammo, Projectile projectile, @Nullable AbstractArrow arrow, ModDataNBT persistentData, boolean primary) {
    // 委托到无弹药重载，确保逻辑一致
    onProjectileLaunch(tool, modifier, shooter, projectile, arrow, persistentData, primary);
  }

  @Override
  public boolean onProjectileHitEntity(ModifierNBT modifiers, ModDataNBT persistentData, ModifierEntry modifier, Projectile projectile, EntityHitResult hit, @Nullable LivingEntity attacker, @Nullable LivingEntity target) {
      return false;
  }

  @Override
  public void onProjectileHitBlock(ModifierNBT modifiers, ModDataNBT persistentData, ModifierEntry modifier, Projectile projectile, BlockHitResult hit, @Nullable LivingEntity attacker) {
    ProjectileHitModifierHook.super.onProjectileHitBlock(modifiers, persistentData, modifier, projectile, hit, attacker);
  }
}
