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

    /** Компактный снимок состояния сущности для буфера истории (интерполируется по времени). */
    public record Snapshot(
            long timeMs,
            double x, double y, double z,
            float bodyYaw, float headYaw, float headPitch,
            double horizSpeed,
            int activeMask,
            PoseKind kind,
            @Nullable LyingPose lying,
            @Nullable EmotePoseReader.EmoteFrame emote,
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
        EmotePoseReader.EmoteFrame emote = null;
        PoseKind kind;

        if (lying != null) {
            kind = lying.hanging() ? PoseKind.HANGING : PoseKind.LYING_BACK;
        } else {
            if (e instanceof Player p && !e.level().isClientSide) {
                emote = EmotePoseReader.read(p.getUUID());
            }
            if (emote != null) {
                kind = PoseKind.EMOTE;
            } else if (e instanceof Player p && Postures.shownPosture(p) == RpCoreAPI.Posture.LAY) {
                lying = LyingPose.onGround(e.yBodyRot);
                kind = PoseKind.LYING_BACK;
            } else if (isSitting(e)) {
                kind = PoseKind.SITTING;
            } else if (isCrawlingOrSwimming(e)) {
                kind = PoseKind.CRAWLING;
            } else if (e.isCrouching()) {
                kind = PoseKind.CROUCHING;
            } else {
                int weapon = weaponStance(e, bp);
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
                e.getX(), e.getY(), e.getZ(),
                e.yBodyRot, e.getYHeadRot(), e.getXRot(),
                horizSpeed,
                activeMask,
                kind,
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
            return buildEmote(s, u);
        }
        return buildUpright(s, u, legRunPadPx);
    }

    // ------------------------------------------------------------------ стоя, присед, сидя, с оружием, подвешенный

    private static BodySkeleton buildUpright(Snapshot s, double u, double legRunPadPx) {
        float bodyYaw = s.kind == PoseKind.HANGING && s.lying != null ? s.lying.yaw() : s.bodyYaw;
        Frame root = Frame.fromYaw(bodyYaw);
        Vec3 origin = new Vec3(s.x, s.y, s.z);

        double hipY = 12.0;
        double hipZ = 0.0;
        double torsoPitch = 0.0;
        double chestExtraPitch = 0.0;

        double rThighPitch = 0.0, rKneeBend = 0.0, rThighRoll = 0.0;
        double lThighPitch = 0.0, lKneeBend = 0.0, lThighRoll = 0.0;

        double rArmPitch = 0.0, rArmYaw = 0.0, rArmRoll = 0.0, rElbowBend = 0.0;
        double lArmPitch = 0.0, lArmYaw = 0.0, lArmRoll = 0.0, lElbowBend = 0.0;

        switch (s.kind) {
            case CROUCHING -> {
                // В приседе таз чуть ниже и сдвинут назад, спина наклонена вперёд, колени согнуты.
                hipY = 10.2;
                hipZ = -2.2;
                torsoPitch = Math.toRadians(28.0);
                chestExtraPitch = Math.toRadians(4.0);
                rThighPitch = lThighPitch = Math.toRadians(-32.0);
                rKneeBend = lKneeBend = Math.toRadians(36.0);
                rArmPitch = lArmPitch = Math.toRadians(18.0);
            }
            case SITTING -> {
                // Сидя: таз опущен, бёдра вперёд ~82°, голени вниз.
                hipY = 6.5;
                hipZ = -1.0;
                rThighPitch = lThighPitch = Math.toRadians(-82.0);
                rThighRoll = Math.toRadians(6.0);
                lThighRoll = Math.toRadians(-6.0);
                rKneeBend = lKneeBend = Math.toRadians(80.0);
                rArmPitch = lArmPitch = Math.toRadians(-25.0);
                rElbowBend = lElbowBend = Math.toRadians(-25.0);
            }
            case HOLDING_ARM -> {
                // Оружие в руках у груди (от бедра / наготове).
                rArmPitch = Math.toRadians(-52.0);
                rArmYaw = Math.toRadians(-14.0);
                rElbowBend = Math.toRadians(-32.0);
                lArmPitch = Math.toRadians(-58.0);
                lArmYaw = Math.toRadians(26.0);
                lElbowBend = Math.toRadians(-35.0);
            }
            case AIMING -> {
                // Прицеливание: обе руки подняты перед грудью и плечом.
                rArmPitch = Math.toRadians(-85.0);
                rArmYaw = Math.toRadians(-16.0);
                rElbowBend = Math.toRadians(-18.0);
                lArmPitch = Math.toRadians(-82.0);
                lArmYaw = Math.toRadians(32.0);
                lElbowBend = Math.toRadians(-24.0);
            }
            default -> {}
        }

        Obb[] out = new Obb[SkeletonBox.COUNT];

        // Точка поясницы / таза
        Vec3 pelvis = add(origin, root, 0, hipY * u, hipZ * u);

        // Живот (от поясницы вверх на 5 пикселей)
        Frame abdF = root.pitchForward(torsoPitch);
        Vec3 abdCenter = add(pelvis, abdF, 0, 2.5 * u, 0);
        out[SkeletonBox.ABDOMEN.ordinal()] = abdF.toObb(abdCenter, 4.0 * u, 2.5 * u, 2.0 * u);

        // Грудь (от верха живота вверх на 7 пикселей)
        Vec3 midSpine = add(pelvis, abdF, 0, 5.0 * u, 0);
        Frame chestF = abdF.pitchForward(chestExtraPitch);
        Vec3 chestCenter = add(midSpine, chestF, 0, 3.5 * u, 0);
        out[SkeletonBox.CHEST.ordinal()] = chestF.toObb(chestCenter, 4.0 * u, 3.5 * u, 2.0 * u);

        // Шея и голова (8x8x8 от верха груди)
        Vec3 neck = add(midSpine, chestF, 0, 7.0 * u, 0);
        double headRelYaw = Math.toRadians(Mth.wrapDegrees(s.headYaw - bodyYaw));
        double headPitchRad = Math.toRadians(Mth.clamp(s.headPitch, -85f, 85f));
        Frame headF = chestF.yaw(headRelYaw).pitchForward(headPitchRad);
        Vec3 headCenter = add(neck, headF, 0, 4.0 * u, 0);
        out[SkeletonBox.HEAD.ordinal()] = headF.toObb(headCenter, 4.0 * u, 4.0 * u, 4.0 * u);

        // Руки: пивот плеча на 2 пикселя ниже верха груди и ±6 пикселей вбок
        buildArm(out, true, neck, chestF, u, rArmPitch, rArmYaw, rArmRoll, rElbowBend);
        buildArm(out, false, neck, chestF, u, lArmPitch, lArmYaw, lArmRoll, lElbowBend);

        // Ноги: пивот бедра в pelvis ±2 пикселя вбок
        buildLeg(out, true, pelvis, root, u, rThighPitch, 0.0, rThighRoll, rKneeBend, legRunPadPx);
        buildLeg(out, false, pelvis, root, u, lThighPitch, 0.0, lThighRoll, lKneeBend, legRunPadPx);

        return new BodySkeleton(out, s.activeMask, s.kind);
    }

    // ------------------------------------------------------------------ лёжа на спине (DownedPose / BodyStubRenderer)

    private static BodySkeleton buildLyingBack(Snapshot s, double u) {
        LyingPose lp = s.lying != null ? s.lying : LyingPose.onGround(s.bodyYaw);
        // Сначала строим ровный скелет относительно (0,0,0) с yaw = 0, затем применяем мировую матрицу DownedPose:
        // сдвиг ступней на dir * forwardShift + (0, lift, 0) и наклон назад на 90° (голова в -dir, лицо вверх +Y).
        Snapshot localSnap = new Snapshot(s.timeMs, 0, 0, 0, 0f, 0f, 0f, 0.0, s.activeMask, PoseKind.STANDING, null, null, s.scale);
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
        Snapshot localSnap = new Snapshot(s.timeMs, 0, 0, 0, 0f, Mth.wrapDegrees(s.headYaw - s.bodyYaw),
                Mth.clamp(s.headPitch + 55f, -60f, 60f), 0.0, s.activeMask, PoseKind.STANDING, null, null, s.scale);
        BodySkeleton upright = buildUpright(localSnap, u, 0.0);

        double yawRad = Math.toRadians(s.bodyYaw);
        double dirX = -Math.sin(yawRad), dirZ = Math.cos(yawRad);
        double rightX = -Math.cos(yawRad), rightZ = -Math.sin(yawRad);

        // В ванильной позе плавания точка игрока — у груди/живота, голова идёт вперёд (+dir), ноги назад (-dir), лицо вниз (-Y).
        double baseX = s.x - dirX * 0.9;
        double baseY = s.y + 0.24;
        double baseZ = s.z - dirZ * 0.9;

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

    // ------------------------------------------------------------------ эмоции Emotecraft (включая /sit и /lay)

    private static BodySkeleton buildEmote(Snapshot s, double u) {
        EmotePoseReader.EmoteFrame em = s.emote;
        Frame root = Frame.fromYaw(s.bodyYaw);
        // В player-animation-lib сдвиг body задаётся в модельных пикселях (ось Y вниз в модели -> -y вверх в мире).
        Vec3 bodyShift = add(new Vec3(s.x, s.y, s.z), root,
                -em.body().x() * u, (12.0 - em.body().y()) * u, em.body().z() * u);

        Frame bodyF = root.yaw(-em.body().yaw()).pitchForward(em.body().pitch()).roll(em.body().roll());
        Obb[] out = new Obb[SkeletonBox.COUNT];

        // Живот и грудь с учётом возможного bend торса
        Vec3 abdCenter = add(bodyShift, bodyF, 0, 2.5 * u, 0);
        out[SkeletonBox.ABDOMEN.ordinal()] = bodyF.toObb(abdCenter, 4.0 * u, 2.5 * u, 2.0 * u);

        Vec3 midSpine = add(bodyShift, bodyF, 0, 5.0 * u, 0);
        Frame chestF = bodyF.pitchForward(em.body().bend());
        Vec3 chestCenter = add(midSpine, chestF, 0, 3.5 * u, 0);
        out[SkeletonBox.CHEST.ordinal()] = chestF.toObb(chestCenter, 4.0 * u, 3.5 * u, 2.0 * u);

        Vec3 neck = add(midSpine, chestF, 0, 7.0 * u, 0);
        Frame headF = chestF.yaw(-em.head().yaw()).pitchForward(em.head().pitch()).roll(em.head().roll());
        Vec3 headCenter = add(neck, headF, 0, 4.0 * u, 0);
        out[SkeletonBox.HEAD.ordinal()] = headF.toObb(headCenter, 4.0 * u, 4.0 * u, 4.0 * u);

        buildArm(out, true, neck, chestF, u, em.rightArm().pitch(), -em.rightArm().yaw(), em.rightArm().roll(), em.rightArm().bend());
        buildArm(out, false, neck, chestF, u, em.leftArm().pitch(), -em.leftArm().yaw(), em.leftArm().roll(), em.leftArm().bend());

        buildLeg(out, true, bodyShift, bodyF, u, em.rightLeg().pitch(), -em.rightLeg().yaw(), em.rightLeg().roll(), em.rightLeg().bend(), 0.0);
        buildLeg(out, false, bodyShift, bodyF, u, em.leftLeg().pitch(), -em.leftLeg().yaw(), em.leftLeg().roll(), em.leftLeg().bend(), 0.0);

        return new BodySkeleton(out, s.activeMask, PoseKind.EMOTE);
    }

    // ------------------------------------------------------------------ сегменты рук и ног

    private static void buildArm(Obb[] out, boolean rightSide, Vec3 neck, Frame chestF, double u,
                                 double pitch, double yaw, double roll, double elbowBend) {
        double side = rightSide ? 1.0 : -1.0;
        // Пивот плеча: ±6 пикс. вбок, -2 пикс. вниз от верха груди.
        Vec3 shoulder = add(neck, chestF, side * 6.0 * u, -2.0 * u, 0);
        Frame upperF = chestF.yaw(yaw).pitchForward(pitch).roll(roll);
        // Верхний сегмент 5 пикс.: от +2 выше пивота до -3 ниже пивота (центр на -0,5 от пивота).
        Vec3 upperCenter = add(shoulder, upperF, 0, -0.5 * u, 0);
        out[(rightSide ? SkeletonBox.RIGHT_UPPER_ARM : SkeletonBox.LEFT_UPPER_ARM).ordinal()] =
                upperF.toObb(upperCenter, 2.0 * u, 2.5 * u, 2.0 * u);

        // Сустав локтя: -3 пикс. от пивота плеча; нижний сегмент 7 пикс. вниз.
        Vec3 elbow = add(shoulder, upperF, 0, -3.0 * u, 0);
        Frame lowerF = upperF.pitchForward(elbowBend);
        Vec3 lowerCenter = add(elbow, lowerF, 0, -3.5 * u, 0);
        out[(rightSide ? SkeletonBox.RIGHT_LOWER_ARM : SkeletonBox.LEFT_LOWER_ARM).ordinal()] =
                lowerF.toObb(lowerCenter, 2.0 * u, 3.5 * u, 2.0 * u);
    }

    private static void buildLeg(Obb[] out, boolean rightSide, Vec3 pelvis, Frame pelvisF, double u,
                                 double pitch, double yaw, double roll, double kneeBend, double runPadPx) {
        double side = rightSide ? 1.0 : -1.0;
        Vec3 hip = add(pelvis, pelvisF, side * 2.0 * u, 0, 0);
        Frame upperF = pelvisF.yaw(yaw).pitchForward(pitch).roll(roll);
        Vec3 upperCenter = add(hip, upperF, 0, -3.0 * u, 0);
        double hz = (2.0 + runPadPx) * u;
        out[(rightSide ? SkeletonBox.RIGHT_UPPER_LEG : SkeletonBox.LEFT_UPPER_LEG).ordinal()] =
                upperF.toObb(upperCenter, 2.0 * u, 3.0 * u, hz);

        Vec3 knee = add(hip, upperF, 0, -6.0 * u, 0);
        Frame lowerF = upperF.pitchForward(kneeBend);
        Vec3 lowerCenter = add(knee, lowerF, 0, -3.0 * u, 0);
        out[(rightSide ? SkeletonBox.RIGHT_LOWER_LEG : SkeletonBox.LEFT_LOWER_LEG).ordinal()] =
                lowerF.toObb(lowerCenter, 2.0 * u, 3.0 * u, hz);
    }

    private static Vec3 add(Vec3 origin, Frame f, double dr, double du, double df) {
        return new Vec3(
                origin.x + f.rx * dr + f.ux * du + f.fx * df,
                origin.y + f.ry * dr + f.uy * du + f.fy * df,
                origin.z + f.rz * dr + f.uz * du + f.fz * df
        );
    }

    /** Ортонормированный локальный базис кости: right (+X), up (+Y), forward (+Z). */
    private record Frame(
            double rx, double ry, double rz,
            double ux, double uy, double uz,
            double fx, double fy, double fz
    ) {
        static Frame fromYaw(float yawDeg) {
            double y = Math.toRadians(yawDeg);
            double sin = Math.sin(y), cos = Math.cos(y);
            return new Frame(
                    -cos, 0.0, -sin,
                    0.0, 1.0, 0.0,
                    -sin, 0.0, cos
            );
        }

        /**
         * Наклон вперёд/назад вокруг оси {@code right} в конвенции ModelPart.xRot:
         * положительный угол наклоняет верх (+up) вперёд (+forward), а низ (-up, свисающие руки и ноги) уводит назад (-forward);
         * отрицательный угол поднимает свисающую руку или ногу вперёд (+forward).
         */
        Frame pitchForward(double rad) {
            if (Math.abs(rad) < 1e-7) return this;
            double c = Math.cos(rad), s = Math.sin(rad);
            return new Frame(
                    rx, ry, rz,
                    ux * c + fx * s, uy * c + fy * s, uz * c + fz * s,
                    fx * c - ux * s, fy * c - uy * s, fz * c - uz * s
            );
        }

        /** Поворот вокруг локальной вертикали {@code up} (положительный — вправо по часовой сверху, как yRot в Minecraft). */
        Frame yaw(double rad) {
            if (Math.abs(rad) < 1e-7) return this;
            double c = Math.cos(rad), s = Math.sin(rad);
            return new Frame(
                    rx * c - fx * s, ry * c - fy * s, rz * c - fz * s,
                    ux, uy, uz,
                    fx * c + rx * s, fy * c + ry * s, fz * c + rz * s
            );
        }

        /** Отведение вбок вокруг оси {@code forward}: положительный угол отводит нижний конец (-up) вправо (+right). */
        Frame roll(double rad) {
            if (Math.abs(rad) < 1e-7) return this;
            double c = Math.cos(rad), s = Math.sin(rad);
            return new Frame(
                    rx * c + ux * s, ry * c + uy * s, rz * c + uz * s,
                    ux * c - rx * s, uy * c - ry * s, uz * c - rz * s,
                    fx, fy, fz
            );
        }

        Obb toObb(Vec3 center, double hx, double hy, double hz) {
            return new Obb(center.x, center.y, center.z, rx, ry, rz, ux, uy, uz, fx, fy, fz, hx, hy, hz);
        }
    }
}
