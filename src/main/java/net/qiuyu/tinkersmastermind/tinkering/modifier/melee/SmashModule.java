package net.qiuyu.tinkersmastermind.tinkering.modifier.melee;

import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.qiuyu.tinkersmastermind.TinkersMastermind;
import net.qiuyu.tinkersmastermind.compat.SkillAnimations;
import slimeknights.mantle.data.loadable.primitive.FloatLoadable;
import slimeknights.mantle.data.loadable.record.RecordLoadable;
import slimeknights.mantle.data.predicate.IJsonPredicate;
import slimeknights.tconstruct.common.Sounds;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.common.network.TinkerNetwork;
import slimeknights.tconstruct.library.json.LevelingValue;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.build.ConditionalStatModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.GeneralInteractionModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InteractionSource;
import slimeknights.tconstruct.library.modifiers.modules.util.ModifierCondition;
import slimeknights.tconstruct.library.module.HookProvider;
import slimeknights.tconstruct.library.module.ModuleHook;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.helper.ToolAttackUtil;
import slimeknights.tconstruct.library.tools.helper.ToolDamageUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.stat.ToolStats;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.tools.data.ModifierIds;
import slimeknights.tconstruct.tools.modules.interaction.sling.SlingModule;

import java.util.List;

/**
 * 蓄力锤击: 右键蓄力, 松开时对面前扇形范围内的所有敌人造成伤害并将其击飞.
 * 力度不超过 {@link #MIN_FORCE} 时既不造成伤害也不击飞; 刚过门槛时为1倍伤害, 力度达到1时为满倍率伤害 (大锤约需蓄力5秒).
 * @param forceMultiplier     击飞力度倍率
 * @param drawtimeMultiplier  蓄力时间倍率, 满蓄时间为 20 * 倍率 / (拉弓速度 * 攻速) tick
 * @param damageMultiplier    满力度时的伤害倍率, 为0时只击飞不造成伤害
 * @param range               锤击半径 (格)
 * @param angle               锤击扇形的半角 (度)
 */
public record SmashModule(LevelingValue forceMultiplier, float drawtimeMultiplier, float damageMultiplier, float range, float angle,
                          IJsonPredicate<LivingEntity> target, ModifierCondition<IToolStackView> condition) implements SlingModule, MeleeHitModifierHook, MeleeDamageModifierHook {
  /** 不超过该力度时不造成伤害也不击飞 */
  private static final float MIN_FORCE = 0.2f;
  private static final List<ModuleHook<?>> DEFAULT_HOOKS = HookProvider.<SmashModule>defaultHooks(ModifierHooks.GENERAL_INTERACT, ModifierHooks.TOOL_USING, ModifierHooks.MELEE_HIT, ModifierHooks.MELEE_DAMAGE);
  public static final RecordLoadable<SmashModule> LOADER = RecordLoadable.create(
    FORCE_FIELD, DRAWTIME_FIELD,
    FloatLoadable.FROM_ZERO.requiredField("damage_multiplier", SmashModule::damageMultiplier),
    FloatLoadable.FROM_ZERO.defaultField("range", 5f, SmashModule::range),
    FloatLoadable.FROM_ZERO.defaultField("angle", 60f, SmashModule::angle),
    TARGET_FIELD, ModifierCondition.TOOL_FIELD,
    SmashModule::new);
  /** 工具持久化数据中的临时标记, 表示锤击正在进行: 取消普通击退并提高伤害 */
  private static final ResourceLocation IS_SMASHING = new ResourceLocation(TinkersMastermind.MOD_ID, "is_smashing");

  @Override
  public RecordLoadable<SmashModule> getLoader() {
    return LOADER;
  }

  @Override
  public List<ModuleHook<?>> getDefaultHooks() {
    return DEFAULT_HOOKS;
  }

  @Override
  public float beforeMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damage, float baseKnockback, float knockback) {
    if (tool.getPersistentData().getBoolean(IS_SMASHING)) {
      return 0;
    }
    return knockback;
  }

  @Override
  public float getMeleeDamage(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float baseDamage, float damage) {
    if (tool.getPersistentData().getBoolean(IS_SMASHING)) {
      damage *= damageMultiplier;
    }
    return damage;
  }

  /**
   * 用三叉戟的单手举起姿势代替弹弓默认的拉弓姿势: 拉弓是双手姿势, 会把副手也拽成瞄准状态,
   * 换成单手姿势后副手保持原版持握 (盾牌等). 第一人称由 SkillFirstPersonRenderer 另行渲染.
   */
  @Override
  public UseAnim getUseAction(IToolStackView tool, ModifierEntry modifier) {
    return ModifierUtil.blockWhileCharging(tool, UseAnim.SPEAR);
  }

  @Override
  public InteractionResult onToolUse(IToolStackView tool, ModifierEntry modifier, Player player, InteractionHand hand, InteractionSource source) {
    // override to add in attack speed consideration
    if (!tool.isBroken() && source == InteractionSource.RIGHT_CLICK && condition.matches(tool, modifier)) {
      // apply use item speed always
      float speed = ConditionalStatModifierHook.getModifiedStat(tool, player, ToolStats.DRAW_SPEED);
      // for melee weapons, also multiply in attack speed
      if (tool.hasTag(TinkerTags.Items.MELEE_WEAPON)) {
        speed *= tool.getStats().get(ToolStats.ATTACK_SPEED);
      }
      tool.getPersistentData().putInt(GeneralInteractionModifierHook.KEY_DRAWTIME, (int)Math.ceil(20f * drawtimeMultiplier / speed));
      GeneralInteractionModifierHook.startUsing(tool, modifier.getId(), player, hand);
      return InteractionResult.SUCCESS;
    }
    return InteractionResult.PASS;
  }

  @Override
  public void sling(IToolStackView tool, ModifierEntry modifier, LivingEntity entity, int chargeTime, ModifierEntry activeModifier) {
    Level level = entity.level();
    if (level.isClientSide || !(entity instanceof Player player)) {
      return;
    }
    float force = getForce(tool, modifier, player, chargeTime);
    if (force > MIN_FORCE) {
      // 蓄力足够就播放砸下动作, 即使没有砸到目标 (需要客户端装有 playerAnimator)
      SkillAnimations.play(player, SkillAnimations.SMASH_SLAM);
      List<LivingEntity> targets = findTargets(player);
      if (!targets.isEmpty()) {
        // 力度换算为攻击冷却: 刚过门槛时为1倍伤害, 力度达到1时为满倍率伤害
        float cooldown = Math.min(1, 0.6124f + (force - MIN_FORCE) * 0.3876f * 1.25f);
        InteractionHand hand = player.getUsedItemHand();
        for (LivingEntity target : targets) {
          // melee tools also do damage as a treat
          if (damageMultiplier > 0 && tool.hasTag(TinkerTags.Items.MELEE) && ToolAttackUtil.canPerformAttack(tool) && ToolAttackUtil.isAttackable(player, target)) {
            attack(tool, player, hand, target, cooldown);
          }
          launch(player, target, force);
        }

        // spawn the bonk particle
        ToolAttackUtil.spawnAttackParticle(TinkerTools.bonkAttackParticle.get(), player, 0.6d);

        // cooldowns and stuff
        level.playSound(null, player.getX(), player.getY(), player.getZ(), Sounds.BONK.getSound(), player.getSoundSource(), 1, 0.5f);
        player.causeFoodExhaustion(0.2F);
        player.getCooldowns().addCooldown(tool.getItem(), 100);
        ToolDamageUtil.damageAnimated(tool, 1, player, hand, modifier.getId());
        return;
      }
    }
    // play failure sound
    if (ModifierUtil.isActiveModifier(tool, modifier, activeModifier)) {
      level.playSound(null, player.getX(), player.getY(), player.getZ(), Sounds.BONK.getSound(), player.getSoundSource(), 1, 1f);
    }
  }

  /** 力度 = 蓄力进度 * (弹射伤害 + 击退等级/2) / 2 * 速度, 每级缓冲减半, 与旧版 SlingModifier#getForce 相同 */
  private float getForce(IToolStackView tool, ModifierEntry modifier, LivingEntity living, int chargeTime) {
    float knockback = tool.getModifierLevel(ModifierIds.knockback) / 2f;
    float force = getCharge(tool, modifier, chargeTime)
                  * (ConditionalStatModifierHook.getModifiedStat(tool, living, ToolStats.PROJECTILE_DAMAGE) + knockback) / 2f
                  * ConditionalStatModifierHook.getModifiedStat(tool, living, ToolStats.VELOCITY);
    force /= Math.pow(2, tool.getModifierLevel(ModifierIds.padded));
    return force * forceMultiplier.compute(modifier);
  }

  /** 找出面前扇形范围内, 与玩家之间没有方块阻挡的敌人 */
  private List<LivingEntity> findTargets(Player player) {
    // 只取水平朝向, 低头砸地时范围依然贴着地面展开
    Vec3 look = player.getLookAngle();
    Vec3 forward = new Vec3(look.x, 0, look.z);
    forward = forward.lengthSqr() > 1.0E-4 ? forward.normalize() : Vec3.directionFromRotation(0, player.getYRot());
    double minDot = Math.cos(Math.toRadians(angle));
    Vec3 origin = player.position();
    AABB area = player.getBoundingBox().inflate(range, range / 2, range);
    Vec3 facing = forward;
    return player.level().getEntitiesOfClass(LivingEntity.class, area, entity -> {
      if (entity == player || !entity.isAlive() || player.isAlliedTo(entity) || !target.matches(entity)) {
        return false;
      }
      // 不打盔甲架标记, 自己的宠物, 以及不允许攻击的玩家
      if (entity instanceof ArmorStand stand && stand.isMarker()
          || entity instanceof TamableAnimal pet && pet.isOwnedBy(player)
          || entity instanceof Player other && !player.canHarmPlayer(other)) {
        return false;
      }
      Vec3 offset = entity.position().subtract(origin);
      Vec3 flat = new Vec3(offset.x, 0, offset.z);
      double reach = range + entity.getBbWidth() / 2;
      if (flat.lengthSqr() > reach * reach) {
        return false;
      }
      // 贴身的目标不论方向都会被砸到
      if (flat.lengthSqr() > 1 && flat.normalize().dot(facing) < minDot) {
        return false;
      }
      return player.hasLineOfSight(entity);
    });
  }

  /** 以锤击状态攻击目标, 伤害按冷却缩放并乘以伤害倍率 */
  private static void attack(IToolStackView tool, Player player, InteractionHand hand, LivingEntity target, float cooldown) {
    ModDataNBT data = tool.getPersistentData();
    data.putBoolean(IS_SMASHING, true);
    ToolAttackContext.Builder builder = ToolAttackContext.attacker(player).target(target).hand(hand).cooldown(cooldown).extraAttack();
    if (hand == InteractionHand.MAIN_HAND) {
      builder.applyAttributes();
    } else {
      builder.toolAttributes(tool);
    }
    ToolAttackUtil.performAttack(tool, builder.build());
    data.remove(IS_SMASHING);
  }

  /** 击飞目标: 竖直速度等于力度 (受击退抗性削弱), 并轻微推离玩家 */
  private static void launch(Player player, LivingEntity target, float force) {
    double resist = target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
    Vec3 dir = target.position().subtract(player.position()).normalize();
    target.setDeltaMovement(dir.x * 0.15, force * (1.0 - resist), dir.z * 0.15);
    target.hasImpulse = true;
    if (target instanceof ServerPlayer playerMP) {
      TinkerNetwork.getInstance().sendVanillaPacket(new ClientboundSetEntityMotionPacket(target), playerMP);
    }
  }
}
