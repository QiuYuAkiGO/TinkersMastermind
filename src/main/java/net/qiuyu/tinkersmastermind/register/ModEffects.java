package net.qiuyu.tinkersmastermind.register;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.qiuyu.tinkersmastermind.TinkersMastermind;
import net.qiuyu.tinkersmastermind.effects.*;

public class ModEffects {
    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, TinkersMastermind.MOD_ID);
    public static RegistryObject<MobEffect> NO_HEAL = EFFECTS.register("no_heal",()->
    {
        //3个参数:药水类型(好/坏/中)、药水粒子颜色、是否为即时效果(类似于瞬间伤害效果)
        return new NoHealEffect(MobEffectCategory.HARMFUL, 0x660033, false);
    });
    public static RegistryObject<MobEffect> POISON_RESIST = EFFECTS.register("poison_resist",()->
    {
        return new PoisonResistEffect(MobEffectCategory.BENEFICIAL, 0x660033, false);
    });
    public static RegistryObject<MobEffect> FOOT_CLEAN = EFFECTS.register("foot_clean",()->
    {
        return new FootCleanEffect(MobEffectCategory.BENEFICIAL, 0x660033, false);
    });
    public static RegistryObject<MobEffect> FOOT_ODOR = EFFECTS.register("foot_odor",()->
    {
        return new FootOdorEffect(MobEffectCategory.HARMFUL, 0x660033, false);
    });
    public static RegistryObject<MobEffect> CORAL_HARDEN = EFFECTS.register("coral_harden",()->
    {
        return new CoralEffect(MobEffectCategory.BENEFICIAL, 0xFFB6C1, false);
    });
    /** 踉跄: 不能用物品和武器的特殊技, 见 combat.Stagger */
    public static RegistryObject<MobEffect> STAGGER = EFFECTS.register("stagger", StaggerEffect::new);
}
