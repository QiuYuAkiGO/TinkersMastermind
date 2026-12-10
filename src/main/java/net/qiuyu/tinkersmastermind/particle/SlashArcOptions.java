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
 * 剑风粒子 {@code tinkersmastermind:slash_arc} 的参数. 一个粒子就是一整道弧 (代替一堆原版的横扫粒子), 画在粒子所在的水平面上, 圆心是粒子的位置.
 * <p>
 * 弧是按水平朝向摆的椭圆的一段: 向前 (和向后) forward 格、向左右 side 格, 内沿是外沿的 inner 倍. 前沿从 start 度扫到 start + sweep 度
 * (0 为面朝的方向, 正为向左), 用 ticks 个 tick, 按 easing 缓动; 前沿扫过的每一段再用 fade 个 tick 淡出, 剑风淡出时还向外扩一点.
 * 角度可以超过一圈 (转一圈收势时多转的部分), 扫到重叠的地方时先扫过的那段已经淡掉了.
 * <p>
 * 命令: {@code /particle tinkersmastermind:slash_arc <style> <yaw> <forward> <side> <inner> <start> <sweep> <ticks> <fade> <easing> <color> <alpha>}
 * @param style  贴图: {@link #TRAIL} 刀光 (外沿一道亮线), {@link #WIND} 剑风 (宽的风纹)
 * @param yaw    面朝的方向 (度, 同实体的 yRot)
 * @param color  颜色 (0xRRGGBB), 乘在白色贴图上
 * @param alpha  前沿的不透明度 (0~1)
 */
public record SlashArcOptions(int style, float yaw, float forward, float side, float inner, float start, float sweep,
                              int ticks, int fade, int easing, int color, float alpha) implements ParticleOptions {
    public static final int TRAIL = 0;
    public static final int WIND = 1;
    /** 前沿匀速 */
    public static final int LINEAR = 0;
    /** 前沿先慢后快 (二次方), 同动作文件的 EASEINQUAD */
    public static final int EASE_IN = 1;
    /** 前沿两头慢中间快 (余弦), 同代码完成的整圈旋转 */
    public static final int EASE_IN_OUT = 2;

    public static final Codec<SlashArcOptions> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.INT.fieldOf("style").forGetter(SlashArcOptions::style),
        Codec.FLOAT.fieldOf("yaw").forGetter(SlashArcOptions::yaw),
        Codec.FLOAT.fieldOf("forward").forGetter(SlashArcOptions::forward),
        Codec.FLOAT.fieldOf("side").forGetter(SlashArcOptions::side),
        Codec.FLOAT.fieldOf("inner").forGetter(SlashArcOptions::inner),
        Codec.FLOAT.fieldOf("start").forGetter(SlashArcOptions::start),
        Codec.FLOAT.fieldOf("sweep").forGetter(SlashArcOptions::sweep),
        Codec.INT.fieldOf("ticks").forGetter(SlashArcOptions::ticks),
        Codec.INT.fieldOf("fade").forGetter(SlashArcOptions::fade),
        Codec.INT.fieldOf("easing").forGetter(SlashArcOptions::easing),
        Codec.INT.fieldOf("color").forGetter(SlashArcOptions::color),
        Codec.FLOAT.fieldOf("alpha").forGetter(SlashArcOptions::alpha)
    ).apply(instance, SlashArcOptions::new));

    @SuppressWarnings("deprecation")
    public static final ParticleOptions.Deserializer<SlashArcOptions> DESERIALIZER = new ParticleOptions.Deserializer<>() {
        @Override
        public SlashArcOptions fromCommand(ParticleType<SlashArcOptions> type, StringReader reader) throws CommandSyntaxException {
            reader.expect(' ');
            int style = reader.readInt();
            float[] values = new float[6];
            for (int i = 0; i < values.length; i++) {
                reader.expect(' ');
                values[i] = reader.readFloat();
            }
            int[] ints = new int[4];
            for (int i = 0; i < ints.length; i++) {
                reader.expect(' ');
                ints[i] = reader.readInt();
            }
            reader.expect(' ');
            float alpha = reader.readFloat();
            return new SlashArcOptions(style, values[0], values[1], values[2], values[3], values[4], values[5], ints[0], ints[1], ints[2], ints[3], alpha);
        }

        @Override
        public SlashArcOptions fromNetwork(ParticleType<SlashArcOptions> type, FriendlyByteBuf buffer) {
            return new SlashArcOptions(buffer.readByte(), buffer.readFloat(), buffer.readFloat(), buffer.readFloat(), buffer.readFloat(), buffer.readFloat(),
                buffer.readFloat(), buffer.readVarInt(), buffer.readVarInt(), buffer.readByte(), buffer.readInt(), buffer.readFloat());
        }
    };

    public SlashArcOptions {
        style = style == TRAIL ? TRAIL : WIND;
        forward = Math.max(0.1f, forward);
        side = Math.max(0.1f, side);
        inner = Math.max(0, Math.min(0.95f, inner));
        ticks = Math.max(0, Math.min(100, ticks));
        fade = Math.max(1, Math.min(100, fade));
        easing = Math.max(LINEAR, Math.min(EASE_IN_OUT, easing));
        alpha = Math.max(0, Math.min(1, alpha));
    }

    @Override
    public ParticleType<SlashArcOptions> getType() {
        return ModParticles.SLASH_ARC.get();
    }

    @Override
    public void writeToNetwork(FriendlyByteBuf buffer) {
        buffer.writeByte(style);
        buffer.writeFloat(yaw);
        buffer.writeFloat(forward);
        buffer.writeFloat(side);
        buffer.writeFloat(inner);
        buffer.writeFloat(start);
        buffer.writeFloat(sweep);
        buffer.writeVarInt(ticks);
        buffer.writeVarInt(fade);
        buffer.writeByte(easing);
        buffer.writeInt(color);
        buffer.writeFloat(alpha);
    }

    @Override
    public String writeToString() {
        return String.format(Locale.ROOT, "%s %d %.1f %.2f %.2f %.2f %.1f %.1f %d %d %d %d %.2f", BuiltInRegistries.PARTICLE_TYPE.getKey(getType()),
            style, yaw, forward, side, inner, start, sweep, ticks, fade, easing, color, alpha);
    }

    /** 前沿在 progress (0~1, 按时间) 时扫到整道弧的几分之几 */
    public double ease(double progress) {
        return switch (easing) {
            case EASE_IN -> progress * progress;
            case EASE_IN_OUT -> (1 - Math.cos(progress * Math.PI)) / 2;
            default -> progress;
        };
    }

    /** {@link #ease} 反过来: 前沿扫到整道弧的 fraction 时, 时间过了几分之几 */
    public double easeInverse(double fraction) {
        fraction = Math.max(0, Math.min(1, fraction));
        return switch (easing) {
            case EASE_IN -> Math.sqrt(fraction);
            case EASE_IN_OUT -> Math.acos(1 - 2 * fraction) / Math.PI;
            default -> fraction;
        };
    }
}
