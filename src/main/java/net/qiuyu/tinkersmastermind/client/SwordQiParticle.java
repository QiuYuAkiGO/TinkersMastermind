package net.qiuyu.tinkersmastermind.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.qiuyu.tinkersmastermind.particle.SwordQiOptions;

/**
 * 一道往前飞的竖着的剑气, 参数见 {@link SwordQiOptions}. 形状是凸面朝前的月牙 (竖着约 2.4 格高, 中间最厚, 两头收尖), 每帧拼两层网格:
 * <ul>
 *   <li>侧面: 月牙本身, 在包含飞行方向的竖直面里, 外沿是一道亮线 (刀光贴图), 往里淡出; 从侧面看得最清楚.</li>
 *   <li>正面: 沿月牙中线横着展开的一条梭形 (中间宽两头尖), 中线最亮; 从背后 (放剑气的人) 和正面看是一道竖着的刀光.</li>
 * </ul>
 * 两层都正反两面都画. 飞的时候身后拖一道淡一点的残影. 每 tick 往前飞 speed 格, 飞满距离或撞到方块 (剑气中心的高度) 就停下, 用 {@link #FADE} tick 淡出.
 */
public class SwordQiParticle extends TextureSheetParticle {
    /** 月牙外沿的半径 (格) */
    private static final double RADIUS = 1.6;
    /** 月牙上下各张开多少 (弧度): 上下一共 2 × 1.6 × sin 50° ≈ 2.45 格 */
    private static final double HALF_ANGLE = Math.toRadians(50);
    /** 侧面月牙中间最厚多少 (格) */
    private static final double THICKNESS = 0.45;
    /** 正面梭形中间的半宽 (格) */
    private static final double LENS = 0.3;
    private static final int SEGMENTS = 16;
    /** 停下后淡出多少 tick */
    private static final int FADE = 4;
    /** 残影在剑气身后多远 (格) */
    private static final double GHOST_OFFSET = 0.8;

    private final SwordQiOptions qi;
    /** 飞的方向和左边 (水平单位向量) */
    private final Vec3 facing;
    private final Vec3 left;
    /** 已经飞了多远 */
    private double travelled;
    /** 停下 (飞满或撞墙) 时的 age, 还在飞时为 -1 */
    private int stoppedAge = -1;

    protected SwordQiParticle(ClientLevel level, double x, double y, double z, SwordQiOptions qi, SpriteSet sprites) {
        super(level, x, y, z);
        this.qi = qi;
        this.lifetime = Mth.ceil(qi.distance() / qi.speed()) + FADE + 2;
        this.hasPhysics = false;
        this.gravity = 0;
        this.setSprite(sprites.get(0, 1));
        this.setColor((qi.color() >> 16 & 0xFF) / 255f, (qi.color() >> 8 & 0xFF) / 255f, (qi.color() & 0xFF) / 255f);
        this.alpha = qi.alpha();
        double yaw = Math.toRadians(qi.yaw());
        this.facing = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        this.left = new Vec3(Math.cos(yaw), 0, Math.sin(yaw));
    }

    @Override
    public ParticleRenderType getRenderType() {
        return SlashArcParticle.RENDER_TYPE;
    }

    /** 剑气比粒子的碰撞箱大得多, 不按碰撞箱剔除 */
    @Override
    public boolean shouldCull() {
        return false;
    }

    @Override
    protected int getLightColor(float partialTick) {
        return LightTexture.FULL_BRIGHT;
    }

    @Override
    public void tick() {
        xo = x;
        yo = y;
        zo = z;
        if (age++ >= lifetime) {
            remove();
            return;
        }
        if (stoppedAge >= 0) {
            if (age - stoppedAge > FADE) {
                remove();
            }
            return;
        }
        double step = Math.min(qi.speed(), qi.distance() - travelled);
        Vec3 from = new Vec3(x, y, z);
        Vec3 to = from.add(facing.scale(step));
        Entity viewer = Minecraft.getInstance().player;
        if (viewer != null) {
            BlockHitResult block = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, viewer));
            if (block.getType() != HitResult.Type.MISS) {
                to = block.getLocation();
                stoppedAge = age;
            }
        }
        x = to.x;
        z = to.z;
        travelled += step;
        if (travelled >= qi.distance() - 1.0E-6) {
            stoppedAge = age;
        }
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTicks) {
        float time = age + partialTicks;
        float fadeOut = stoppedAge < 0 ? 1 : 1 - Math.min(1, (time - stoppedAge) / FADE);
        float fadeIn = Math.min(1, (time + 1) / 2);
        float a = alpha * fadeOut * fadeIn;
        if (a <= 0.01f) {
            return;
        }
        Vec3 cam = camera.getPosition();
        double cx = Mth.lerp(partialTicks, xo, x) - cam.x;
        double cy = Mth.lerp(partialTicks, yo, y) - cam.y;
        double cz = Mth.lerp(partialTicks, zo, z) - cam.z;
        // 残影: 只在飞的时候, 淡一点、小一点
        if (stoppedAge < 0 && travelled > GHOST_OFFSET) {
            crescent(buffer, cx - facing.x * GHOST_OFFSET, cy, cz - facing.z * GHOST_OFFSET, a * 0.35f, 0.9);
        }
        crescent(buffer, cx, cy, cz, a, 1);
    }

    /** 画一个月牙 (侧面加正面), 中心 (凸面最前面那一点) 在 (cx, cy, cz), 相对镜头 */
    private void crescent(VertexConsumer buffer, double cx, double cy, double cz, float a, double scale) {
        float u = sprite.getU(8);
        float vEdge = sprite.getV0();
        // 贴图第 4~5 行 (共 128 行) 最亮
        float vBright = sprite.getV(0.6);
        float vInner = sprite.getV1();
        int light = LightTexture.FULL_BRIGHT;
        int count = SEGMENTS + 1;
        double[][] outer = new double[count][];
        double[][] inner = new double[count][];
        double[][] middle = new double[count][];
        double[][] lensLeft = new double[count][];
        double[][] lensRight = new double[count][];
        double radius = RADIUS * scale;
        for (int k = 0; k < count; k++) {
            double theta = -HALF_ANGLE + 2 * HALF_ANGLE * k / SEGMENTS;
            double cos = Math.cos(theta);
            double sin = Math.sin(theta);
            // 中间最厚, 两头收尖
            double taper = Math.pow(Math.max(0, Math.cos(Math.PI / 2 * theta / HALF_ANGLE)), 0.7);
            double forward = radius * (cos - 1);
            double up = radius * sin;
            double px = cx + facing.x * forward;
            double py = cy + up;
            double pz = cz + facing.z * forward;
            // 往月牙圆心那边 (向后、向中间) 收
            double thick = THICKNESS * scale * taper;
            double rx = facing.x * cos;
            double rz = facing.z * cos;
            outer[k] = new double[] {px, py, pz};
            inner[k] = new double[] {px - rx * thick, py - sin * thick, pz - rz * thick};
            double mx = px - rx * thick * 0.4;
            double my = py - sin * thick * 0.4;
            double mz = pz - rz * thick * 0.4;
            double lens = LENS * scale * taper;
            middle[k] = new double[] {mx, my, mz};
            lensLeft[k] = new double[] {mx + left.x * lens, my, mz + left.z * lens};
            lensRight[k] = new double[] {mx - left.x * lens, my, mz - left.z * lens};
        }
        for (int k = 0; k + 1 < count; k++) {
            quad(buffer, inner[k], outer[k], outer[k + 1], inner[k + 1], u, vInner, vEdge, a, light);
            quad(buffer, lensLeft[k], middle[k], middle[k + 1], lensLeft[k + 1], u, vInner, vBright, a, light);
            quad(buffer, lensRight[k], middle[k], middle[k + 1], lensRight[k + 1], u, vInner, vBright, a, light);
        }
    }

    /** 一个四边形, 正反两面都画: p0、p3 用 vFrom, p1、p2 用 vTo */
    private void quad(VertexConsumer buffer, double[] p0, double[] p1, double[] p2, double[] p3, float u, float vFrom, float vTo, float a, int light) {
        vertex(buffer, p0, u, vFrom, a, light);
        vertex(buffer, p1, u, vTo, a, light);
        vertex(buffer, p2, u, vTo, a, light);
        vertex(buffer, p3, u, vFrom, a, light);
        vertex(buffer, p3, u, vFrom, a, light);
        vertex(buffer, p2, u, vTo, a, light);
        vertex(buffer, p1, u, vTo, a, light);
        vertex(buffer, p0, u, vFrom, a, light);
    }

    private void vertex(VertexConsumer buffer, double[] pos, float u, float v, float alpha, int light) {
        buffer.vertex(pos[0], pos[1], pos[2]).uv(u, v).color(rCol, gCol, bCol, alpha).uv2(light).endVertex();
    }

    public record Provider(SpriteSet sprites) implements ParticleProvider<SwordQiOptions> {
        @Override
        public Particle createParticle(SwordQiOptions options, ClientLevel level, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed) {
            return new SwordQiParticle(level, x, y, z, options, sprites);
        }
    }
}
