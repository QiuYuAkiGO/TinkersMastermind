package net.qiuyu.tinkersmastermind.client;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.qiuyu.tinkersmastermind.TinkersMastermind;
import net.qiuyu.tinkersmastermind.compat.PlayerAnimatorCompat;
import net.qiuyu.tinkersmastermind.compat.SkillAnimations;
import net.qiuyu.tinkersmastermind.register.ModBlockEntities;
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

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(NetherFortressCompassItemProperties::register);
        // playerAnimator 是可选依赖, 只有加载了它才启用派生技动作
        if (SkillAnimations.isAvailable()) {
            event.enqueueWork(PlayerAnimatorCompat::init);
        }
    }
}
