package net.qiuyu.tinkersmastermind.client;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterItemDecorationsEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.registries.ForgeRegistries;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.qiuyu.tinkersmastermind.TinkersMastermind;
import net.qiuyu.tinkersmastermind.compat.PlayerAnimatorCompat;
import net.qiuyu.tinkersmastermind.compat.SkillAnimations;
import net.qiuyu.tinkersmastermind.register.ModBlockEntities;
import net.qiuyu.tinkersmastermind.register.ModParticles;
import net.qiuyu.tinkersmastermind.tinkering.modifier.ranged.BigSmashingModule;
import slimeknights.tconstruct.library.client.modifiers.FluidModifierModel;
import slimeknights.tconstruct.library.client.modifiers.ModifierModelManager.ModifierModelRegistrationEvent;

@Mod.EventBusSubscriber(modid = TinkersMastermind.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class TinkersMastermindClient {
    @SubscribeEvent
    public static void registerBlockEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.FORGING_TABLE.get(), ForgingTableRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.MODULAR_DISPLAY_FRAME.get(), ModularDisplayFrameRenderer::new);
    }

    @SubscribeEvent
    public static void registerModifierModels(ModifierModelRegistrationEvent event) {
        event.registerModel(new ResourceLocation(TinkersMastermind.MOD_ID, "big_smashing_fluid"), new FluidModifierModel.Unbaked(BigSmashingModule.TANK_HELPER));
    }

    /** 蓄力攻击的蓄力条, 画在经验条的位置 (蓄力时经验条不画); 盾值条, 画在准星下方 */
    @SubscribeEvent
    public static void registerOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.EXPERIENCE_BAR.id(), ChargeBarOverlay.ID, ChargeBarOverlay::render);
        event.registerAbove(VanillaGuiOverlay.CROSSHAIR.id(), ShieldGuardOverlay.ID, ShieldGuardOverlay::render);
    }

    /** 刀光、剑风 (一整道弧), 两张贴图见 particles/slash_arc.json; 剑气 (竖着的月牙, 往前飞), 贴图见 particles/sword_qi.json */
    @SubscribeEvent
    public static void registerParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ModParticles.SLASH_ARC.get(), SlashArcParticle.Provider::new);
        event.registerSpriteSet(ModParticles.SWORD_QI.get(), SwordQiParticle.Provider::new);
    }

    /** 储气的气格, 画在物品栏里耐久条下面; 挂在所有匠魂工具上, 没有储气的不画 (见 QiBarDecorator) */
    @SubscribeEvent
    public static void registerItemDecorations(RegisterItemDecorationsEvent event) {
        for (Item item : ForgeRegistries.ITEMS) {
            if (item instanceof IModifiable) {
                event.register(item, QiBarDecorator.INSTANCE);
            }
        }
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(NetherFortressCompassItemProperties::register);
        // playerAnimator 是可选依赖, 只有加载了它才启用派生技动作
        if (SkillAnimations.isAvailable()) {
            event.enqueueWork(PlayerAnimatorCompat::init);
        }
    }
}
