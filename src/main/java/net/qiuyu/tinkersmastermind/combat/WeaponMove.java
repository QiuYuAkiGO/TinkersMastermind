package net.qiuyu.tinkersmastermind.combat;

import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import slimeknights.mantle.data.loadable.Loadables;
import slimeknights.mantle.data.loadable.primitive.BooleanLoadable;
import slimeknights.mantle.data.loadable.primitive.EnumLoadable;
import slimeknights.mantle.data.loadable.primitive.FloatLoadable;
import slimeknights.mantle.data.loadable.primitive.IntLoadable;
import slimeknights.mantle.data.loadable.record.RecordLoadable;

import javax.annotation.Nullable;
import java.util.Locale;

/**
 * 一招: 播放的动作, 以及这一下的玩法数值.
 * @param animation       动作 id, 对应 {@code assets/<namespace>/player_animation/<path>.json}
 * @param raisedAnimation 举着武器 (跳斩起跳、从较高处下落举刀) 时改用的动作, 为 null 时总是用 animation
 * @param damage          伤害倍率, 只作用于这一下打中的那个目标, 1 为不变
 * @param knockback       额外击退, 按击退附魔的等级算 (1 级 = 原版击退 I 多出来的那么多), 加在武器本身和疾跑的击退上; 0 为不加
 * @param shieldBreak     破盾等级: 打在举着的盾上时扣盾值的倍率, 或直接破盾, 见 {@link ShieldBreak}
 * @param stagger         打中时给目标踉跄多少 tick (被盾挡下时只有这一下破了盾才给), 0 为不给, 见 {@link Stagger}
 * @param hitEffect       打中时给目标的效果 (例如敲头的缓慢), 规则同踉跄: 被盾挡下时只有这一下破了盾才给; 为 null 时不给
 * @param missEffect      这一招落空 (没打到任何实体) 时给出招者自己的效果, 为 null 时不给
 * @param dualStrike      双持同时打: 打中时副手的武器也打同一个目标一下 (伤害叠加), 出招时副手也进入攻击间隔, 见 {@link DualWield}
 * @param cooldownReduction 出招后 (打中或挥空) 攻击冷却减少的比例 (0~1): 冷却从这个进度开始恢复, 下一下少等这么多; 0 为不减.
 *                          两端各自在原版重置攻击冷却之后补上, 见 {@link ActionState#reduceCooldown}
 */
public record WeaponMove(ResourceLocation animation, @Nullable ResourceLocation raisedAnimation, float damage, float knockback, ShieldBreak shieldBreak,
                         int stagger, @Nullable MoveEffect hitEffect, @Nullable MoveEffect missEffect, boolean dualStrike, float cooldownReduction) {
    /**
     * 招式带的一个药水效果: 打中时给目标 (hit_effect), 或落空时给出招者自己 (miss_effect)
     * @param effect   效果
     * @param duration 时长 (tick)
     * @param level    等级, 从 1 开始 (1 = 原版的 I 级)
     */
    public record MoveEffect(MobEffect effect, int duration, int level) {
        public static final RecordLoadable<MoveEffect> LOADER = RecordLoadable.create(
            Loadables.MOB_EFFECT.requiredField("effect", MoveEffect::effect),
            IntLoadable.FROM_ONE.requiredField("duration", MoveEffect::duration),
            IntLoadable.FROM_ONE.defaultField("level", 1, MoveEffect::level),
            MoveEffect::new);

        /** 给这个实体加上这个效果 (服务端); source 为给效果的人, 没有时为 null. 已经有同样的效果时按原版规则 (更强或更久的覆盖) */
        public void apply(LivingEntity entity, @Nullable Entity source) {
            if (!entity.level().isClientSide) {
                entity.addEffect(new MobEffectInstance(effect, duration, level - 1), source);
            }
        }
    }

    /** 写在词条模块里的一招, 格式同 {@link #fromJson} */
    public static final RecordLoadable<WeaponMove> LOADER = RecordLoadable.create(
        Loadables.RESOURCE_LOCATION.requiredField("animation", WeaponMove::animation),
        Loadables.RESOURCE_LOCATION.nullableField("raised_animation", WeaponMove::raisedAnimation),
        FloatLoadable.FROM_ZERO.defaultField("damage", 1f, WeaponMove::damage),
        FloatLoadable.FROM_ZERO.defaultField("knockback", 0f, WeaponMove::knockback),
        new EnumLoadable<>(ShieldBreak.class).defaultField("shield_break", ShieldBreak.NONE, WeaponMove::shieldBreak),
        IntLoadable.FROM_ZERO.defaultField("stagger", 0, WeaponMove::stagger),
        MoveEffect.LOADER.nullableField("hit_effect", WeaponMove::hitEffect),
        MoveEffect.LOADER.nullableField("miss_effect", WeaponMove::missEffect),
        BooleanLoadable.INSTANCE.defaultField("dual_strike", false, WeaponMove::dualStrike),
        FloatLoadable.PERCENT.defaultField("cooldown_reduction", 0f, WeaponMove::cooldownReduction),
        WeaponMove::new);

    /** 不加击退、不特别破盾的一招 */
    public WeaponMove(ResourceLocation animation, @Nullable ResourceLocation raisedAnimation, float damage) {
        this(animation, raisedAnimation, damage, 0, ShieldBreak.NONE, 0, null, null, false, 0);
    }

    /** 按是否举着武器选择动作 */
    public ResourceLocation animation(boolean raised) {
        return raised && raisedAnimation != null ? raisedAnimation : animation;
    }

    /**
     * 从招式文件读取一招:
     * <pre>{"animation": "tinkersmastermind:chop_quick_strike", "raised_animation": "tinkersmastermind:chop_strike", "damage": 1.0, "knockback": 0, "shield_break": "high", "stagger": 40,
     *  "hit_effect": {"effect": "minecraft:slowness", "duration": 15, "level": 5}, "miss_effect": {"effect": "minecraft:mining_fatigue", "duration": 60, "level": 2}, "dual_strike": true, "cooldown_reduction": 0.2}</pre>
     * 只有 animation 必填; shield_break 的写法见 {@link ShieldBreak}, 写小写; hit_effect、miss_effect 的 level 从 1 开始, 默认 1
     */
    public static WeaponMove fromJson(JsonObject json) {
        ResourceLocation animation = new ResourceLocation(GsonHelper.getAsString(json, "animation"));
        ResourceLocation raised = json.has("raised_animation") ? new ResourceLocation(GsonHelper.getAsString(json, "raised_animation")) : null;
        float damage = GsonHelper.getAsFloat(json, "damage", 1f);
        float knockback = GsonHelper.getAsFloat(json, "knockback", 0f);
        if (damage < 0 || knockback < 0) {
            throw new JsonSyntaxException("damage and knockback must not be negative, got " + damage + " and " + knockback);
        }
        ShieldBreak shieldBreak = ShieldBreak.NONE;
        if (json.has("shield_break")) {
            String name = GsonHelper.getAsString(json, "shield_break");
            try {
                shieldBreak = ShieldBreak.valueOf(name.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw new JsonSyntaxException("Unknown shield_break " + name);
            }
        }
        int stagger = GsonHelper.getAsInt(json, "stagger", 0);
        if (stagger < 0) {
            throw new JsonSyntaxException("stagger must not be negative, got " + stagger);
        }
        MoveEffect hitEffect = json.has("hit_effect") ? MoveEffect.LOADER.convert(json.get("hit_effect"), "hit_effect") : null;
        MoveEffect missEffect = json.has("miss_effect") ? MoveEffect.LOADER.convert(json.get("miss_effect"), "miss_effect") : null;
        float cooldownReduction = GsonHelper.getAsFloat(json, "cooldown_reduction", 0f);
        if (cooldownReduction < 0 || cooldownReduction > 1) {
            throw new JsonSyntaxException("cooldown_reduction must be between 0 and 1, got " + cooldownReduction);
        }
        return new WeaponMove(animation, raised, damage, knockback, shieldBreak, stagger, hitEffect, missEffect, GsonHelper.getAsBoolean(json, "dual_strike", false),
            cooldownReduction);
    }

    /** 网络包里的一招 (服务端把选定的招式转发给周围玩家) */
    public void write(FriendlyByteBuf buffer) {
        buffer.writeResourceLocation(animation);
        buffer.writeNullable(raisedAnimation, FriendlyByteBuf::writeResourceLocation);
        buffer.writeFloat(damage);
        buffer.writeFloat(knockback);
        buffer.writeEnum(shieldBreak);
        buffer.writeVarInt(stagger);
        buffer.writeNullable(hitEffect, MoveEffect.LOADER::encode);
        buffer.writeNullable(missEffect, MoveEffect.LOADER::encode);
        buffer.writeBoolean(dualStrike);
        buffer.writeFloat(cooldownReduction);
    }

    public static WeaponMove read(FriendlyByteBuf buffer) {
        return new WeaponMove(buffer.readResourceLocation(), buffer.readNullable(FriendlyByteBuf::readResourceLocation), buffer.readFloat(), buffer.readFloat(),
            buffer.readEnum(ShieldBreak.class), buffer.readVarInt(), buffer.readNullable(MoveEffect.LOADER::decode), buffer.readNullable(MoveEffect.LOADER::decode),
            buffer.readBoolean(), buffer.readFloat());
    }
}
