package net.qiuyu.tinkersmastermind.register;

import com.mojang.serialization.Codec;
import net.minecraft.core.particles.ParticleType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.qiuyu.tinkersmastermind.TinkersMastermind;
import net.qiuyu.tinkersmastermind.particle.SlashArcOptions;
import net.qiuyu.tinkersmastermind.particle.SwordQiOptions;

/** 粒子类型. 客户端的粒子工厂在 TinkersMastermindClient 里注册 */
public final class ModParticles {
    private ModParticles() {}

    public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, TinkersMastermind.MOD_ID);

    /** 一整道刀光或剑风, 见 {@link SlashArcOptions}. 总是显示 (不受"粒子效果: 减少"影响), 它是招式本身的一部分 */
    public static final RegistryObject<ParticleType<SlashArcOptions>> SLASH_ARC = PARTICLES.register("slash_arc",
        () -> new ParticleType<>(true, SlashArcOptions.DESERIALIZER) {
            @Override
            public Codec<SlashArcOptions> codec() {
                return SlashArcOptions.CODEC;
            }
        });

    /** 往前飞的一道竖着的剑气, 见 {@link SwordQiOptions}. 同上总是显示 */
    public static final RegistryObject<ParticleType<SwordQiOptions>> SWORD_QI = PARTICLES.register("sword_qi",
        () -> new ParticleType<>(true, SwordQiOptions.DESERIALIZER) {
            @Override
            public Codec<SwordQiOptions> codec() {
                return SwordQiOptions.CODEC;
            }
        });
}
