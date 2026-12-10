package net.qiuyu.tinkersmastermind.register;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.qiuyu.tinkersmastermind.TinkersMastermind;
import net.qiuyu.tinkersmastermind.combat.BackstepModule;
import net.qiuyu.tinkersmastermind.combat.ChargeAttackModule;
import net.qiuyu.tinkersmastermind.combat.ComboBranchModule;
import net.qiuyu.tinkersmastermind.combat.GuardModule;
import net.qiuyu.tinkersmastermind.combat.QiEnergyModule;
import net.qiuyu.tinkersmastermind.combat.StanceModule;
import net.qiuyu.tinkersmastermind.tinkering.modifier.DumbModifier;
import net.qiuyu.tinkersmastermind.tinkering.modifier.SwingDebugModifier;
import net.qiuyu.tinkersmastermind.tinkering.modifier.defense.*;
import net.qiuyu.tinkersmastermind.tinkering.modifier.melee.*;
import net.qiuyu.tinkersmastermind.tinkering.modifier.ranged.BigSmashingModule;
import net.qiuyu.tinkersmastermind.tinkering.modifier.ranged.BlusterModifier;
import net.qiuyu.tinkersmastermind.tinkering.modifier.ranged.ChargeModifier;
import net.qiuyu.tinkersmastermind.tinkering.modifier.ranged.DoubleShotModifier;
import net.qiuyu.tinkersmastermind.tinkering.modifier.ranged.FeedingModifier;
import slimeknights.tconstruct.library.modifiers.modules.ModifierModule;
import slimeknights.tconstruct.library.modifiers.util.ModifierDeferredRegister;
import slimeknights.tconstruct.library.modifiers.util.StaticModifier;
import slimeknights.tconstruct.library.modifiers.Modifier;
public class ModModifiers {
    public static final ModifierDeferredRegister MODIFIERS = ModifierDeferredRegister.create(TinkersMastermind.MOD_ID);
    public ModModifiers() {
        MODIFIERS.register(FMLJavaModLoadingContext.get().getModEventBus());
    }
    /** Registers the loaders for data-driven modifier modules */
    public static void initModules() {
        ModifierModule.LOADER.register(new ResourceLocation(TinkersMastermind.MOD_ID, "big_smashing"), BigSmashingModule.LOADER);
        ModifierModule.LOADER.register(new ResourceLocation(TinkersMastermind.MOD_ID, "smash"), SmashModule.LOADER);
        ModifierModule.LOADER.register(new ResourceLocation(TinkersMastermind.MOD_ID, "charge_attack"), ChargeAttackModule.LOADER);
        ModifierModule.LOADER.register(new ResourceLocation(TinkersMastermind.MOD_ID, "combo_branch"), ComboBranchModule.LOADER);
        ModifierModule.LOADER.register(new ResourceLocation(TinkersMastermind.MOD_ID, "backstep"), BackstepModule.LOADER);
        ModifierModule.LOADER.register(new ResourceLocation(TinkersMastermind.MOD_ID, "stance"), StanceModule.LOADER);
        ModifierModule.LOADER.register(new ResourceLocation(TinkersMastermind.MOD_ID, "guard"), GuardModule.LOADER);
        ModifierModule.LOADER.register(new ResourceLocation(TinkersMastermind.MOD_ID, "qi_energy"), QiEnergyModule.LOADER);
    }
    public static final StaticModifier<RottenModifier> Rotten = MODIFIERS.register("rotten", RottenModifier::new);
    public static final StaticModifier<HungryModifier> Hungry = MODIFIERS.register("hungry", HungryModifier::new);
    public static final StaticModifier<FootOdorModifier> FootOdor = MODIFIERS.register("foot_odor", FootOdorModifier::new);
    public static final StaticModifier<BlusterModifier> Bluster = MODIFIERS.register("bluster", BlusterModifier::new);
    public static final StaticModifier<HeavyPoisonModifier> HeavyPoison = MODIFIERS.register("heavy_poison", HeavyPoisonModifier::new);
    public static final StaticModifier<FeedingModifier> Feeding = MODIFIERS.register("feeding", FeedingModifier::new);
    public static final StaticModifier<PoisonSparkleModifier> PoisonSparkle = MODIFIERS.register("poison_sparkle", PoisonSparkleModifier::new);
    public static final StaticModifier<PoisonErosionModifier> PoisonErosion = MODIFIERS.register("poison_erosion", PoisonErosionModifier::new);
    public static final StaticModifier<Modifier> DoubleShot = MODIFIERS.register("double_shot", DoubleShotModifier::new);
    public static final StaticModifier<Modifier> CoralHealing = MODIFIERS.register("coral_healing", CoralHealingModifier::new);
    public static final StaticModifier<Modifier> CoralBoost = MODIFIERS.register("coral_boost", CoralBoostModifier::new);
    public static final StaticModifier<Modifier> CoralHardening = MODIFIERS.register("coral_hardening", CoralHardeningModifier::new);
    public static final StaticModifier<Modifier> Charge = MODIFIERS.register("charge", ChargeModifier::new);
    public static final StaticModifier<Modifier> ShieldBreaking = MODIFIERS.register("shield_breaking", ShieldBreaking::new);
    public static final StaticModifier<Modifier> Stickin = MODIFIERS.register("stickin",StickinModifier::new);
    public static final StaticModifier<Modifier> LeapSlash = MODIFIERS.register("leap_slash",LeapSlashModifier::new);
    public static final StaticModifier<DumbModifier> Dumb = MODIFIERS.register("dumb", DumbModifier::new);
    /** 出招调试, 只能用命令添加, 见 {@link SwingDebugModifier} */
    public static final StaticModifier<SwingDebugModifier> SwingDebug = MODIFIERS.register("swing_debug", SwingDebugModifier::new);
}
