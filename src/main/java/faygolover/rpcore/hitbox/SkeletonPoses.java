package faygolover.rpcore.hitbox;

import faygolover.rpcore.api.BodyProvider;
import faygolover.rpcore.api.RpCoreAPI;
import faygolover.rpcore.api.hitbox.BodySkeleton;
import faygolover.rpcore.api.hitbox.LyingPose;
import faygolover.rpcore.api.hitbox.Obb;
import faygolover.rpcore.api.hitbox.PoseKind;
import faygolover.rpcore.api.hitbox.SkeletonBox;
import faygolover.rpcore.pose.Postures;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Построение 11 ориентированных коробок ({@link BodySkeleton}) по серверному состоянию сущности.
 * Рост игроков и человеческих тел всегда фиксирован (1 пиксель = {@link Obb#PIXEL} блока, высота 1,875),
 * чтобы модели Figura и анкета роста не давали преимущества в бою (docs/20_hit_design.md §3).
 */
public final class SkeletonPoses {
    private SkeletonPoses() {}

    private static final double PX = Obb.PIXEL;
    /** На сколько блоков опускается модель, сидящая прямо на земле. */
    private static final double GROUND_SIT_DROP = 0.6;
    /** PlayerRenderer.getRenderOffset: присевшего игра рисует на 0,125 блока ниже. */
    private static final double CROUCH_RENDER_DROP = 0.125;

    /** Компактный снимок состояния сущности для буфера истории (интерполируется по времени). */
    public record Snapshot(
            long timeMs,
            double x, double y, double z,
            float bodyYaw, float headYaw, float headPitch,
            double horizSpeed,
            int activeMask,
            PoseKind kind,
            int weapon,
            @Nullable LyingPose lying,
            @Nullable ModelPose emote,
            double scale
    ) {
        public Snapshot lerp(Snapshot next, double alpha) {
            float t = (float) Mth.clamp(alpha, 0.0, 1.0);
            LyingPose lp = t < 0.5f ? this.lying : next.lying;
            if (this.lying != null && next.lying != null && this.lying.hanging() == next.lying.hanging()) {
                lp = new LyingPose(
                        Mth.rotLerp(t, this.lying.yaw(), next.lying.yaw()),
                        Mth.lerp(t, this.lying.forwardShift(), next.lying.forwardShift()),
                        Mth.lerp(t, this.lying.lift(), next.lying.lift()),
                        this.lying.hanging());
            }
            return new Snapshot(
                    Math.round(Mth.lerp(alpha, this.timeMs, next.timeMs)),
                    Mth.lerp(alpha, this.x, next.x),
                    Mth.lerp(alpha, this.y, next.y),
                    Mth.lerp(alpha, this.z, next.z),
                    Mth.rotLerp(t, this.bodyYaw, next.bodyYaw),
                    Mth.rotLerp(t, this.headYaw, next.headYaw),
                    Mth.lerp(t, this.headPitch, next.headPitch),
                    Mth.lerp(alpha, this.horizSpeed, next.horizSpeed),
                    t < 0.5f ? this.activeMask : next.activeMask,
                    t < 0.5f ? this.kind : next.kind,
                    t < 0.5f ? this.weapon : next.weapon,
                    lp,
                    t < 0.5f ? this.emote : next.emote,
                    this.scale
            );
        }
    }

    public static Snapshot capture(LivingEntity e, long nowMs) {
        BodyProvider bp = RpCoreAPI.body();
        int activeMask = bp != null ? bp.skeletonActiveBoxes(e) : SkeletonBox.ALL_MASK;
        LyingPose lying = bp != null ? bp.skeletonLyingPose(e) : null;
        ModelPose emote = null;
        PoseKind kind;
        double y = e.getY();
        int weapon = lying == null ? weaponStance(e, bp) : 0;

        if (lying != null) {
            kind = lying.hanging() ? PoseKind.HANGING : PoseKind.LYING_BACK;
        } else {
            if (e instanceof Player p && !e.level().isClientSide) {
                emote = EmotePoseReader.read(p.getUUID(), ModelPose.standing(headRelYaw(e.getYHeadRot(), e.yBodyRot), headPitch(e.getXRot())));
            }
            if (emote != null) {
                kind = PoseKind.EMOTE;
            } else if (e instanceof Player p && Postures.shownPosture(p) == RpCoreAPI.Posture.LAY) {
                lying = LyingPose.onGround(e.yBodyRot);
                kind = PoseKind.LYING_BACK;
            } else if (isSitting(e)) {
                kind = PoseKind.SITTING;
                // /sit без Emotecraft: сидит на земле, а не на сиденье транспорта.
                if (e.getVehicle() == null) y -= GROUND_SIT_DROP;
            } else if (isCrawlingOrSwimming(e)) {
                kind = PoseKind.CRAWLING;
            } else if (e.isCrouching()) {
                kind = PoseKind.CROUCHING;
            } else {
                kind = weapon == 2 ? PoseKind.AIMING : weapon == 1 ? PoseKind.HOLDING_ARM : PoseKind.STANDING;
            }
        }

        double dx = e.getX() - e.xo;
        double dz = e.getZ() - e.zo;
        double horizSpeed = Math.sqrt(dx * dx + dz * dz);
        // Для игроков и тел масштаб строго 1.0; для крупных/мелких мобов-NPC масштабируем от стандартного 1,8.
        double scale = (e instanceof Player || lying != null) ? 1.0
                : Mth.clamp(e.getBbHeight() / 1.8, 0.5, 2.0);

        return new Snapshot(
                nowMs,
                e.getX(), y, e.getZ(),
                e.yBodyRot, e.getYHeadRot(), e.getXRot(),
                horizSpeed,
                activeMask,
                kind,
                weapon,
                lying,
                emote,
                scale
        );
    }

    private static boolean isSitting(LivingEntity e) {
        if (e instanceof Player p && Postures.shownPosture(p) == RpCoreAPI.Posture.SIT) return true;
        Entity v = e.getVehicle();
        return v != null && v.shouldRiderSit();
    }

    private static boolean isCrawlingOrSwimming(LivingEntity e) {
        Pose p = e.getPose();
        return p == Pose.SWIMMING || p == Pose.FALL_FLYING;
    }

    private static int weaponStance(LivingEntity e, @Nullable BodyProvider bp) {
        if (bp != null) {
            int s = bp.skeletonWeaponStance(e);
            if (s > 0) return s;
        }
        if (e.isUsingItem()) {
            UseAnim anim = e.getUseItem().getUseAnimation();
            if (anim == UseAnim.BOW || anim == UseAnim.CROSSBOW || anim == UseAnim.SPYGLASS) return 2;
            if (anim == UseAnim.BLOCK) return 1;
        }
        ItemStack main = e.getMainHandItem();
        if (main.getItem() instanceof CrossbowItem && CrossbowItem.isCharged(main)) return 1;
        return 0;
    }

    public static BodySkeleton build(Snapshot s) {
        double u = PX * s.scale;
        // Дополнительная полуглубина коробок ног на бегу (до +2 пикселей при быстром беге).
        double legRunPadPx = (s.kind == PoseKind.STANDING || s.kind == PoseKind.HOLDING_ARM || s.kind == PoseKind.AIMING)
                ? Mth.clamp((s.horizSpeed - 0.08) * 8.0, 0.0, 2.0) : 0.0;

        if (s.kind == PoseKind.LYING_BACK && s.lying != null) {
            return buildLyingBack(s, u);
        }
        if (s.kind == PoseKind.CRAWLING) {
            return buildCrawling(s, u);
        }
        if (s.kind == PoseKind.EMOTE && s.emote != null) {
            return s.emote.build(s.x, s.y, s.z, s.bodyYaw, u, 0.0, s.activeMask, PoseKind.EMOTE);
        }
        return buildUpright(s, u, legRunPadPx);
    }

    static double headRelYaw(float headYaw, float bodyYaw) {
        return Math.toRadians(Mth.wrapDegrees(headYaw - bodyYaw));
    }

    static double headPitch(float pitch) {
        return Math.toRadians(Mth.clamp(pitch, -90f, 90f));
    }

    // ------------------------------------------------------------------ стоя, присед, сидя, с оружием, подвешенный

    /** Углы и точки крепления — те же, что ставит {@code HumanoidModel.setupAnim}, чтобы коробки совпадали с картинкой. */
    private static BodySkeleton buildUpright(Snapshot s, double u, double legRunPadPx) {
        float bodyYaw = s.kind == PoseKind.HANGING && s.lying != null ? s.lying.yaw() : s.bodyYaw;
        ModelPose pose = ModelPose.standing(headRelYaw(s.headYaw, bodyYaw), headPitch(s.headPitch));
        double y = s.y;
        switch (s.kind) {
            case CROUCHING -> {
                pose = pose.crouching();
                y -= CROUCH_RENDER_DROP * s.scale;
            }
            case SITTING -> pose = pose.riding();
            default -> {}
        }
        int weapon = switch (s.kind) {
            case HOLDING_ARM -> 1;
            case AIMING -> 2;
            case CROUCHING, SITTING -> s.weapon;
            default -> 0;
        };
        if (weapon > 0) pose = pose.withWeapon(weapon == 2);
        return pose.build(s.x, y, s.z, bodyYaw, u, legRunPadPx, s.activeMask, s.kind);
    }

    // ------------------------------------------------------------------ лёжа на спине (DownedPose / BodyStubRenderer)

    private static BodySkeleton buildLyingBack(Snapshot s, double u) {
        LyingPose lp = s.lying != null ? s.lying : LyingPose.onGround(s.bodyYaw);
        // Сначала строим ровный скелет относительно (0,0,0) с yaw = 0, затем применяем мировую матрицу DownedPose:
        // сдвиг ступней на dir * forwardShift + (0, lift, 0) и наклон назад на 90° (голова в -dir, лицо вверх +Y).
        Snapshot localSnap = new Snapshot(s.timeMs, 0, 0, 0, 0f, 0f, 0f, 0.0, s.activeMask, PoseKind.STANDING, 0, null, null, s.scale);
        BodySkeleton upright = buildUpright(localSnap, u, 0.0);

        double yawRad = Math.toRadians(lp.yaw());
        double dirX = -Math.sin(yawRad), dirZ = Math.cos(yawRad);
        double rightX = -Math.cos(yawRad), rightZ = -Math.sin(yawRad);

        double baseX = s.x + dirX * lp.forwardShift();
        double baseY = s.y + lp.lift();
        double baseZ = s.z + dirZ * lp.forwardShift();

        // Отображение локальных осей стоящего (yaw=0: right=(-1,0,0), up=(0,1,0), forward=(0,0,1)) в лежащего на спине:
        // local (-X = +1*right_lying? нет: в yaw=0 стоя right=(-1,0,0), значит мировой X = -localRight):
        // Проверим для любой точки p = (-lx, ly, lz) стоящего при yaw=0:
        // lx = -p.x (координата вдоль правого бока), ly = p.y (высота от ступней), lz = p.z (вперёд от спины к груди).
        // При падении назад на 90°:
        // правый бок остаётся (rightX, 0, rightZ), высота от ступней уходит в -dir = (-dirX, 0, -dirZ),
        // а направление «вперёд от спины к груди» уходит строго вверх (0, +1, 0)!
        Obb[] out = new Obb[SkeletonBox.COUNT];
        for (SkeletonBox b : SkeletonBox.VALUES) {
            Obb o = upright.box(b);
            Vec3 c = mapLyingPoint(o.cx, o.cy, o.cz, baseX, baseY, baseZ, rightX, rightZ, dirX, dirZ);
            Vec3 r = mapLyingVec(o.rx, o.ry, o.rz, rightX, rightZ, dirX, dirZ);
            Vec3 up = mapLyingVec(o.ux, o.uy, o.uz, rightX, rightZ, dirX, dirZ);
            Vec3 fw = mapLyingVec(o.fx, o.fy, o.fz, rightX, rightZ, dirX, dirZ);
            out[b.ordinal()] = new Obb(c.x, c.y, c.z, r.x, r.y, r.z, up.x, up.y, up.z, fw.x, fw.y, fw.z, o.hx, o.hy, o.hz);
        }
        return new BodySkeleton(out, s.activeMask, PoseKind.LYING_BACK);
    }

    private static Vec3 mapLyingPoint(double x0, double y0, double z0,
                                      double bx, double by, double bz,
                                      double rx, double rz, double dx, double dz) {
        double lat = -x0; // в yaw=0 правая сторона была -X
        return new Vec3(
                bx + rx * lat - dx * y0,
                by + z0,
                bz + rz * lat - dz * y0
        );
    }

    private static Vec3 mapLyingVec(double vx0, double vy0, double vz0,
                                    double rx, double rz, double dx, double dz) {
        double lat = -vx0;
        return new Vec3(
                rx * lat - dx * vy0,
                vz0,
                rz * lat - dz * vy0
        );
    }

    // ------------------------------------------------------------------ ползком / плавание (лицом вниз, голова вперёд)

    private static BodySkeleton buildCrawling(Snapshot s, double u) {
        // HumanoidModel в позе плавания: голова поднята на 45°, руки вытянуты вперёд.
        BodySkeleton upright = ModelPose.standing(headRelYaw(s.headYaw, s.bodyYaw), -Math.PI / 4).armsForwardProne()
                .build(0, 0, 0, 0f, u, 0.0, s.activeMask, PoseKind.CRAWLING);

        double yawRad = Math.toRadians(s.bodyYaw);
        double dirX = -Math.sin(yawRad), dirZ = Math.cos(yawRad);
        double rightX = -Math.cos(yawRad), rightZ = -Math.sin(yawRad);

        // PlayerRenderer.setupRotations: поворот на −90° и сдвиг (0, −1, 0,3): голова вперёд (+dir), ноги назад, лицо вниз.
        double baseX = s.x - dirX;
        double baseY = s.y + 0.3;
        double baseZ = s.z - dirZ;

        Obb[] out = new Obb[SkeletonBox.COUNT];
        for (SkeletonBox b : SkeletonBox.VALUES) {
            Obb o = upright.box(b);
            double latC = -o.cx;
            Vec3 c = new Vec3(baseX + rightX * latC + dirX * o.cy, baseY - o.cz, baseZ + rightZ * latC + dirZ * o.cy);
            Vec3 r = new Vec3(rightX * (-o.rx) + dirX * o.ry, -o.rz, rightZ * (-o.rx) + dirZ * o.ry);
            Vec3 up = new Vec3(rightX * (-o.ux) + dirX * o.uy, -o.uz, rightZ * (-o.ux) + dirZ * o.uy);
            Vec3 fw = new Vec3(rightX * (-o.fx) + dirX * o.fy, -o.fz, rightZ * (-o.fx) + dirZ * o.fy);
            out[b.ordinal()] = new Obb(c.x, c.y, c.z, r.x, r.y, r.z, up.x, up.y, up.z, fw.x, fw.y, fw.z, o.hx, o.hy, o.hz);
        }
        return new BodySkeleton(out, s.activeMask, PoseKind.CRAWLING);
    }
}
