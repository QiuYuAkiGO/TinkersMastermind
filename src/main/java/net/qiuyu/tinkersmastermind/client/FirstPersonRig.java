package net.qiuyu.tinkersmastermind.client;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 第一人称武器动作的几何换算. 只依赖 JOML, 不依赖 Minecraft 和 playerAnimator.
 * <p>
 * 思路: 第三人称动作里武器在身体上的位置是确定的, 把镜头放在眼睛处、视线当作身体正前方,
 * 就能算出武器相对镜头的位置和朝向, 第一人称看到的挥动方向、刀身角度和第三人称完全一致.
 * 动作开始和结束时, 再按动作的占比在原版第一人称持握和这个姿势之间平滑过渡.
 * <p>
 * 所有矩阵都是"按第三人称持握渲染物品之前"的变换, 镜头空间: 右 = +X, 上 = +Y, 前 = -Z.
 */
public final class FirstPersonRig {
    /** 玩家模型的缩放 (PlayerRenderer#scale) */
    private static final float MODEL_SCALE = 0.9375f;
    /** 眼睛在模型原点 (脖子) 上方多高, 模型单位: 眼高 1.62 格, 脖子在 1.501 * 0.9375 格 */
    private static final float EYE_ABOVE_NECK = (1.62f - 1.501f * MODEL_SCALE) / MODEL_SCALE;
    /**
     * 上身弯曲 (动作里 body 的 bend) 的转轴在脖子下方多远 (模型单位), 同 playerAnimator 的 IBendHelper#rotateMatrixStack.
     * 第三人称只有装了 bendy-lib 才会弯曲
     */
    private static final float BEND_PIVOT = 0.375f;
    /** 握把上的转动中心, 在物品的局部坐标里 (单位: 格), 原版手持工具和匠魂大型工具相差不到半个像素 */
    private static final float GRIP_Y = 0.015f;
    private static final float GRIP_Z = 0.09f;

    /**
     * 镜头相对眼睛的偏移 (格): 退到眼睛后方、下方一点. 这样武器离镜头约 1 格, 和原版第一人称手持物品差不多大,
     * 劈、斜砍、剑花的大部分过程都在视野里. 都为 0 时镜头就在眼睛处, 武器会大得多, 劈到底时会出视野
     */
    static final float CAMERA_BACK = 0.5f;
    static final float CAMERA_UP = -0.2f;

    private FirstPersonRig() {}

    /**
     * 第三人称动作里持武器那只手的姿势, 数值和 playerAnimator 的一致 (角度为弧度, 位置为像素)
     * @param weight   动作占比, 0 为原版姿势, 1 为完全按动作
     * @param left     武器在左手 (动作镜像)
     * @param armPivot 手臂转轴位置 (默认值加上动作里的位移)
     * @param itemPos  动作里手持物品的位移, 不含握把修正
     */
    public record Pose(float weight, boolean left, float bodyYaw, float bendAxis, float bend,
                       Vector3f armPivot, Vector3f armRot, Vector3f itemPos, Vector3f itemRot) {}

    /** 平移 + 旋转 + 缩放, 交给 PoseStack 时法线也会跟着正确旋转 */
    public record Transform(Vector3f translation, Quaternionf rotation, Vector3f scale) {}

    /**
     * 让手持物品绕握把转动所需的位移 (像素). playerAnimator 转动手持物品时绕的是手掌前面的一个固定点,
     * 先平移再依次乘 Z、Y、X 轴旋转 (v' = pos + Rz·Ry·Rx·v), 补上这段位移就相当于绕握把转动
     */
    public static Vector3f gripOffset(float x, float y, float z) {
        if (x == 0 && y == 0 && z == 0) {
            return new Vector3f();
        }
        double a = GRIP_Y * Math.cos(x) - GRIP_Z * Math.sin(x);
        double b = GRIP_Y * Math.sin(x) + GRIP_Z * Math.cos(x);
        double rx = b * Math.sin(y), ry = a, rz = b * Math.cos(y);
        double gx = rx * Math.cos(z) - ry * Math.sin(z);
        double gy = rx * Math.sin(z) + ry * Math.cos(z);
        return new Vector3f((float) -gx * 16, (float) (GRIP_Y - gy) * 16, (float) (GRIP_Z - rz) * 16);
    }

    /** 第三人称动作里的武器, 从眼睛 (加上 {@link #CAMERA_BACK} 偏移) 看过去的变换 */
    public static Matrix4f thirdPerson(Pose pose, boolean slim) {
        Matrix4f m = new Matrix4f().translate(0, -CAMERA_UP, -CAMERA_BACK);
        // body yaw 为正时整个人向左转, 转轴竖直穿过身体中心, 也就是镜头所在的竖线
        m.rotateY(pose.bodyYaw());
        // 镜头空间 -> 模型空间 (右 = -X, 上 = -Y), 原点移到脖子
        m.scale(MODEL_SCALE).rotateZ((float) Math.PI).translate(0, EYE_ABOVE_NECK, 0);
        // 上身弯曲, 手臂跟着上身转
        if (pose.bend() != 0) {
            float axis = -pose.bendAxis();
            m.translate(0, BEND_PIVOT, 0)
                .rotate(pose.bend(), (float) Math.cos(axis), 0, (float) Math.sin(axis))
                .translate(0, -BEND_PIVOT, 0);
        }
        // 手臂 (ModelPart#translateAndRotate, 纤细模型的手往里收半个像素)
        Vector3f pivot = pose.armPivot();
        float slimShift = slim ? (pose.left() ? -0.5f : 0.5f) : 0;
        m.translate((pivot.x + slimShift) / 16, pivot.y / 16, pivot.z / 16)
            .rotateZYX(pose.armRot().z, pose.armRot().y, pose.armRot().x);
        // 手持物品图层 (ItemInHandLayer#renderArmWithItem)
        m.rotateX((float) -Math.PI / 2).rotateY((float) Math.PI).translate((pose.left() ? -1 : 1) / 16f, 0.125f, -0.625f);
        // playerAnimator 的手持物品变换, 加上握把修正
        Vector3f rot = pose.itemRot();
        Vector3f pos = new Vector3f(pose.itemPos()).add(gripOffset(rot.x, rot.y, rot.z));
        return m.translate(pos.x / 16, pos.y / 16, pos.z / 16).rotateZ(rot.z).rotateY(rot.y).rotateX(rot.x);
    }

    /**
     * 原版第一人称正常持握 (不含挥手), 换算成按第三人称持握渲染时的变换
     * @param firstPerson 物品模型的第一人称展示变换
     * @param thirdPerson 物品模型的第三人称展示变换
     */
    public static Matrix4f vanilla(boolean left, float equipProgress, Matrix4f firstPerson, Matrix4f thirdPerson) {
        // ItemInHandRenderer#applyItemArmTransform
        Matrix4f m = new Matrix4f().translate(left ? -0.56f : 0.56f, -0.52f + equipProgress * -0.6f, -0.72f);
        return m.mul(firstPerson).mul(new Matrix4f(thirdPerson).invert());
    }

    /** 按占比在两个变换之间过渡: 位置线性插值, 朝向球面插值 */
    public static Transform blend(Matrix4f from, Matrix4f to, float weight) {
        Vector3f translation = from.getTranslation(new Vector3f()).lerp(to.getTranslation(new Vector3f()), weight);
        // 矩阵带缩放, 要用 getUnnormalizedRotation 取旋转
        Quaternionf rotation = from.getUnnormalizedRotation(new Quaternionf()).slerp(to.getUnnormalizedRotation(new Quaternionf()), weight).normalize();
        Vector3f scale = from.getScale(new Vector3f()).lerp(to.getScale(new Vector3f()), weight);
        return new Transform(translation, rotation, scale);
    }
}
