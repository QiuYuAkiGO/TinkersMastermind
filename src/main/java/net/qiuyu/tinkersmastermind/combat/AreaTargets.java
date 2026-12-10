package net.qiuyu.tinkersmastermind.combat;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.function.Predicate;

/** 范围攻击 (锤击、转一圈抡、居合横扫等) 找目标 */
public final class AreaTargets {
    private AreaTargets() {}

    /**
     * 玩家水平方向扇形范围内, 和玩家之间没有方块阻挡的敌人. 不打队友、盔甲架标记、自己的宠物和不允许攻击的玩家.
     * 只按水平朝向算, 低头时范围依然贴着地面展开; 贴身 (1 格内) 的目标不论方向都算.
     * @param range     半径 (格)
     * @param halfAngle 扇形的半角 (度), 180 及以上为一整圈
     * @param filter    另外的条件
     */
    public static List<LivingEntity> find(Player player, double range, double halfAngle, Predicate<LivingEntity> filter) {
        double minDot = halfAngle >= 180 ? -2 : Math.cos(Math.toRadians(halfAngle));
        return search(player, player.position(), facing(player), range, range, filter, (forward, side, halfWidth) -> {
            double distanceSq = forward * forward + side * side;
            double reach = range + halfWidth;
            return distanceSq <= reach * reach && forward >= minDot * Math.sqrt(distanceSq);
        });
    }

    /**
     * 蓄力攻击范围 (按水平朝向摆的椭圆, 身前 angle 度或整个) 内, 和玩家之间没有方块阻挡的敌人, 见 {@link ChargeArea}.
     * 以玩家现在的位置和朝向为准; 不打的目标和低头、贴身的处理同 {@link #find(Player, double, double, Predicate)}
     */
    public static List<LivingEntity> find(Player player, ChargeArea area, Predicate<LivingEntity> filter) {
        return find(player, player.position(), facing(player), area, filter);
    }

    /**
     * 同 {@link #find(Player, ChargeArea, Predicate)}, 但范围的中心和朝向另给 (例如先冲刺再打: 冲完的位置, 松开时的朝向)
     * @param origin 椭圆的中心 (一般是玩家脚下)
     * @param facing 面朝的水平方向 (单位向量)
     */
    public static List<LivingEntity> find(Player player, Vec3 origin, Vec3 facing, ChargeArea area, Predicate<LivingEntity> filter) {
        double reach = area.reach();
        double sideReach = area.side();
        double halfAngle = Math.toRadians(area.angle() / 2);
        return search(player, origin, facing, Math.max(reach, sideReach), reach, filter, (forward, side, halfWidth) -> {
            if (!area.fullCircle() && !withinAngle(forward, side, halfAngle, halfWidth)) {
                return false;
            }
            double f = forward / (reach + halfWidth);
            double s = side / (sideReach + halfWidth);
            return f * f + s * s <= 1;
        });
    }

    /**
     * 目标是否在身前 ±halfAngle 的扇面里, 按身体的半宽放宽: 在扇面外时离扇面的边 (从中心出发的射线) 不超过半宽也算.
     * 半角 90° 时就是 "不在身后超过半宽"
     */
    private static boolean withinAngle(double forward, double side, double halfAngle, double halfWidth) {
        double angle = Math.atan2(Math.abs(side), forward);
        if (angle <= halfAngle) {
            return true;
        }
        double distance = Math.sqrt(forward * forward + side * side);
        double over = angle - halfAngle;
        return (over >= Math.PI / 2 ? distance : distance * Math.sin(over)) <= halfWidth;
    }

    /** 冲刺停在挡路的敌人跟前时, 和它之间空出多少格 (两边身体之间) */
    private static final double DASH_GAP = 0.4;

    /**
     * 先冲刺再打 ({@link ChargeArea#dash()}) 能冲多远: 最多 max 格; 路线上有敌人 (在前方、左右离路线不超过两边半宽之和、上下有重叠,
     * 筛选同 {@link #canTarget}) 时停在最近的那个跟前, 免得冲过头把它甩到身后打不到. 方块由移动本身挡住, 这里不管. 两端都能用
     * @param facing 冲的水平方向 (单位向量)
     */
    public static double dashDistance(Player player, Vec3 facing, double max) {
        double halfWidth = player.getBbWidth() / 2;
        AABB body = player.getBoundingBox();
        double best = max;
        for (LivingEntity entity : player.level().getEntitiesOfClass(LivingEntity.class, body.expandTowards(facing.scale(max)).inflate(1),
            entity -> canTarget(player, entity))) {
            AABB box = entity.getBoundingBox();
            if (box.maxY < body.minY || box.minY > body.maxY) {
                continue;
            }
            Vec3 offset = entity.position().subtract(player.position());
            double ahead = offset.x * facing.x + offset.z * facing.z;
            double aside = Math.abs(offset.x * facing.z - offset.z * facing.x);
            double widths = halfWidth + entity.getBbWidth() / 2;
            if (ahead <= 0 || aside > widths) {
                continue;
            }
            best = Math.min(best, Math.max(0, ahead - widths - DASH_GAP));
        }
        return best;
    }

    /** 玩家面朝的水平方向 (单位向量); 正上正下看时用身体的朝向 */
    public static Vec3 facing(Player player) {
        Vec3 look = player.getLookAngle();
        Vec3 forward = new Vec3(look.x, 0, look.z);
        return forward.lengthSqr() > 1.0E-4 ? forward.normalize() : Vec3.directionFromRotation(0, player.getYRot());
    }

    /** 这个朝向 (度, 同实体的 yRot) 的水平单位向量 */
    public static Vec3 facing(float yaw) {
        return Vec3.directionFromRotation(0, yaw);
    }

    /**
     * 范围攻击、剑气共用的筛选: 不打自己、死了的、队友、盔甲架标记、自己的宠物和不允许攻击的玩家
     */
    public static boolean canTarget(Player player, Entity entity) {
        if (entity == player || !entity.isAlive() || entity.isSpectator() || player.isAlliedTo(entity)) {
            return false;
        }
        return !(entity instanceof ArmorStand stand && stand.isMarker()
            || entity instanceof TamableAnimal pet && pet.isOwnedBy(player)
            || entity instanceof Player other && !player.canHarmPlayer(other));
    }

    /** 目标水平位置相对范围中心的形状判定 */
    @FunctionalInterface
    private interface Shape {
        /**
         * @param forward   目标在面朝方向上的距离 (格), 身后为负
         * @param side      目标在左右方向上的距离 (格), 正负不分左右
         * @param halfWidth 目标身体的半宽 (格), 用来放宽范围
         */
        boolean contains(double forward, double side, double halfWidth);
    }

    /**
     * 按形状找目标, 共用的筛选见 {@link #canTarget}; 贴身 (离中心 1 格内) 的不论形状都算; 要求和玩家之间视线没被方块挡住
     * @param horizontal 搜索的水平半径 (格), 形状不超出它
     * @param vertical   上下的搜索高度 (格), 从玩家的碰撞箱往上、往下各多搜一半
     */
    private static List<LivingEntity> search(Player player, Vec3 origin, Vec3 facing, double horizontal, double vertical, Predicate<LivingEntity> filter,
                                             Shape shape) {
        Vec3 offsetBox = origin.subtract(player.position());
        AABB area = player.getBoundingBox().move(offsetBox).inflate(horizontal, vertical / 2, horizontal);
        return player.level().getEntitiesOfClass(LivingEntity.class, area, entity -> {
            if (!canTarget(player, entity) || !filter.test(entity)) {
                return false;
            }
            Vec3 offset = entity.position().subtract(origin);
            double ahead = offset.x * facing.x + offset.z * facing.z;
            double aside = offset.x * facing.z - offset.z * facing.x;
            if (ahead * ahead + aside * aside > 1 && !shape.contains(ahead, aside, entity.getBbWidth() / 2)) {
                return false;
            }
            return player.hasLineOfSight(entity);
        });
    }
}
