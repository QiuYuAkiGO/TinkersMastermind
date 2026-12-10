package net.qiuyu.tinkersmastermind.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.world.phys.Vec3;
import net.qiuyu.tinkersmastermind.TinkersMastermind;
import net.qiuyu.tinkersmastermind.particle.SlashArcOptions;

/**
 * 一整道刀光或剑风, 参数见 {@link SlashArcOptions}. 每帧按前沿扫到的位置重新拼一条弧形的网格: 沿着弧每 5° 一段, 每段一个四边形 (内沿到外沿).
 * 贴图横向不变, 纵向是外沿到内沿; 每段的不透明度按前沿扫过它多久算, 所以前沿最亮, 后面拖着淡出.
 */
public class SlashArcParticle extends TextureSheetParticle {
    /** 同原版的半透明粒子, 只是不写深度: 弧很大, 写深度会把后画的、在它后面的粒子挡掉. 剑气 ({@link SwordQiParticle}) 也用 */
    static final ParticleRenderType RENDER_TYPE = new ParticleRenderType() {
        @Override
        public void begin(BufferBuilder builder, TextureManager textures) {
            RenderSystem.depthMask(false);
            RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_PARTICLES);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
        }

        @Override
        public void end(Tesselator tesselator) {
            tesselator.end();
            RenderSystem.depthMask(true);
        }

        @Override
        public String toString() {
            return TinkersMastermind.MOD_ID + ":slash_arc";
        }
    };
    /** 弧每段多少度 */
    private static final double SEGMENT_DEGREES = 5;

    private final SlashArcOptions arc;
    /** 面朝方向和左边 (水平单位向量) */
    private final Vec3 facing;
    private final Vec3 left;

    protected SlashArcParticle(ClientLevel level, double x, double y, double z, SlashArcOptions arc, SpriteSet sprites) {
        super(level, x, y, z);
        this.arc = arc;
        this.lifetime = arc.ticks() + arc.fade() + 1;
        this.hasPhysics = false;
        this.gravity = 0;
        this.setSprite(sprites.get(arc.style(), 1));
        this.setColor((arc.color() >> 16 & 0xFF) / 255f, (arc.color() >> 8 & 0xFF) / 255f, (arc.color() & 0xFF) / 255f);
        this.alpha = arc.alpha();
        double yaw = Math.toRadians(arc.yaw());
        this.facing = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        this.left = new Vec3(Math.cos(yaw), 0, Math.sin(yaw));
    }

    @Override
    public ParticleRenderType getRenderType() {
        return RENDER_TYPE;
    }

    /** 弧比粒子的碰撞箱大得多, 不按碰撞箱剔除 */
    @Override
    public boolean shouldCull() {
        return false;
    }

    @Override
    protected int getLightColor(float partialTick) {
        return LightTexture.FULL_BRIGHT;
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTicks) {
        float time = age + partialTicks;
        double lead = arc.ease(arc.ticks() <= 0 ? 1 : Math.min(1, time / arc.ticks()));
        int segments = Math.max(8, (int) Math.ceil(Math.abs(arc.sweep()) / SEGMENT_DEGREES));
        // 已经扫过的分点 (占整道弧的几分之几), 最后加上前沿
        int whole = Math.min(segments, (int) Math.floor(lead * segments + 1.0E-6));
        double[] stops = new double[whole + 2];
        int count = 0;
        for (int i = 0; i <= whole; i++) {
            stops[count++] = (double) i / segments;
        }
        if (stops[count - 1] < lead - 1.0E-6) {
            stops[count++] = lead;
        }
        if (count < 2) {
            return;
        }

        Vec3 cam = camera.getPosition();
        double cx = x - cam.x;
        double cy = y - cam.y;
        double cz = z - cam.z;
        float u = sprite.getU(8);
        float vOuter = sprite.getV0();
        float vInner = sprite.getV1();
        int light = getLightColor(partialTicks);

        double[][] outer = new double[count][];
        double[][] inner = new double[count][];
        float[] alphas = new float[count];
        for (int k = 0; k < count; k++) {
            double angle = Math.toRadians(arc.start() + arc.sweep() * stops[k]);
            // 前沿扫过这里多久了 (tick), 换成淡出的进度
            double since = (time - arc.ticks() * arc.easeInverse(stops[k])) / arc.fade();
            double fading = Math.max(0, Math.min(1, since));
            alphas[k] = (float) (alpha * Math.pow(1 - fading, arc.style() == SlashArcOptions.TRAIL ? 2 : 1.5));
            // 剑风淡出时向外扩, 刀光不动
            double grow = arc.style() == SlashArcOptions.TRAIL ? 1 : 0.85 + 0.2 * fading;
            double f = Math.cos(angle) * arc.forward() * grow;
            double s = Math.sin(angle) * arc.side() * grow;
            double px = facing.x * f + left.x * s;
            double pz = facing.z * f + left.z * s;
            outer[k] = new double[] {cx + px, cy, cz + pz};
            inner[k] = new double[] {cx + px * arc.inner(), cy, cz + pz * arc.inner()};
        }

        // 正面朝镜头: 按 (内, 外, 下一段外, 下一段内) 排时法线朝上还是朝下, 和镜头在弧的上面还是下面对比
        double[] a = inner[0], b = outer[0], c = inner[1];
        double normalY = (b[2] - a[2]) * (c[0] - a[0]) - (b[0] - a[0]) * (c[2] - a[2]);
        boolean flip = normalY * -cy < 0;
        for (int k = 0; k + 1 < count; k++) {
            if (alphas[k] <= 0 && alphas[k + 1] <= 0) {
                continue;
            }
            if (flip) {
                vertex(buffer, inner[k + 1], u, vInner, alphas[k + 1], light);
                vertex(buffer, outer[k + 1], u, vOuter, alphas[k + 1], light);
                vertex(buffer, outer[k], u, vOuter, alphas[k], light);
                vertex(buffer, inner[k], u, vInner, alphas[k], light);
            } else {
                vertex(buffer, inner[k], u, vInner, alphas[k], light);
                vertex(buffer, outer[k], u, vOuter, alphas[k], light);
                vertex(buffer, outer[k + 1], u, vOuter, alphas[k + 1], light);
                vertex(buffer, inner[k + 1], u, vInner, alphas[k + 1], light);
            }
        }
    }

    private void vertex(VertexConsumer buffer, double[] pos, float u, float v, float alpha, int light) {
        buffer.vertex(pos[0], pos[1], pos[2]).uv(u, v).color(rCol, gCol, bCol, alpha).uv2(light).endVertex();
    }

    public record Provider(SpriteSet sprites) implements ParticleProvider<SlashArcOptions> {
        @Override
        public Particle createParticle(SlashArcOptions options, ClientLevel level, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed) {
            return new SlashArcParticle(level, x, y, z, options, sprites);
        }
    }
}
