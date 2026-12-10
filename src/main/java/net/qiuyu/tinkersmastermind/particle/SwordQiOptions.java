package net.qiuyu.tinkersmastermind.particle;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.qiuyu.tinkersmastermind.register.ModParticles;

import java.util.Locale;

/**
 * 剑气粒子 {@code tinkersmastermind:sword_qi} 的参数. 一个粒子就是一道竖着的剑气 (月牙形, 凸面朝前), 从粒子的位置 (剑气中心) 沿水平朝向
 * 每 tick 飞 speed 格, 飞满 distance 格或撞到方块就停下淡出. 服务端的判定 (combat.SwordQi) 和它用同样的起点、速度和距离.
 * <p>
 * 命令: {@code /particle tinkersmastermind:sword_qi <yaw> <speed> <distance> <color> <alpha>}
 * @param yaw      飞的方向 (度, 同实体的 yRot)
 * @param speed    每 tick 飞多远 (格)
 * @param distance 一共飞多远 (格)
 * @param color    颜色 (0xRRGGBB), 乘在白色贴图上
 * @param alpha    不透明度 (0~1)
 */
public record SwordQiOptions(float yaw, float speed, float distance, int color, float alpha) implements ParticleOptions {
    public static final Codec<SwordQiOptions> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.FLOAT.fieldOf("yaw").forGetter(SwordQiOptions::yaw),
        Codec.FLOAT.fieldOf("speed").forGetter(SwordQiOptions::speed),
        Codec.FLOAT.fieldOf("distance").forGetter(SwordQiOptions::distance),
        Codec.INT.fieldOf("color").forGetter(SwordQiOptions::color),
        Codec.FLOAT.fieldOf("alpha").forGetter(SwordQiOptions::alpha)
    ).apply(instance, SwordQiOptions::new));

    @SuppressWarnings("deprecation")
    public static final ParticleOptions.Deserializer<SwordQiOptions> DESERIALIZER = new ParticleOptions.Deserializer<>() {
        @Override
        public SwordQiOptions fromCommand(ParticleType<SwordQiOptions> type, StringReader reader) throws CommandSyntaxException {
            float[] values = new float[3];
            for (int i = 0; i < values.length; i++) {
                reader.expect(' ');
                values[i] = reader.readFloat();
            }
            reader.expect(' ');
            int color = reader.readInt();
            reader.expect(' ');
            float alpha = reader.readFloat();
            return new SwordQiOptions(values[0], values[1], values[2], color, alpha);
        }

        @Override
        public SwordQiOptions fromNetwork(ParticleType<SwordQiOptions> type, FriendlyByteBuf buffer) {
            return new SwordQiOptions(buffer.readFloat(), buffer.readFloat(), buffer.readFloat(), buffer.readInt(), buffer.readFloat());
        }
    };

    public SwordQiOptions {
        speed = Math.max(0.05f, Math.min(8, speed));
        distance = Math.max(0, Math.min(128, distance));
        alpha = Math.max(0, Math.min(1, alpha));
    }

    @Override
    public ParticleType<SwordQiOptions> getType() {
        return ModParticles.SWORD_QI.get();
    }

    @Override
    public void writeToNetwork(FriendlyByteBuf buffer) {
        buffer.writeFloat(yaw);
        buffer.writeFloat(speed);
        buffer.writeFloat(distance);
        buffer.writeInt(color);
        buffer.writeFloat(alpha);
    }

    @Override
    public String writeToString() {
        return String.format(Locale.ROOT, "%s %.1f %.2f %.2f %d %.2f", BuiltInRegistries.PARTICLE_TYPE.getKey(getType()), yaw, speed, distance, color, alpha);
    }
}
