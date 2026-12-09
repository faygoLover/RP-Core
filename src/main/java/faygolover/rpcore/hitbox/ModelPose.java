package faygolover.rpcore.hitbox;

import faygolover.rpcore.api.hitbox.BodySkeleton;
import faygolover.rpcore.api.hitbox.Obb;
import faygolover.rpcore.api.hitbox.PoseKind;
import faygolover.rpcore.api.hitbox.SkeletonBox;

/**
 * Поза модели игрока в координатах самой модели: точки крепления в пикселях и углы {@code xRot/yRot/zRot}, как в
 * {@code ModelPart} (Y вниз, Z назад, правая рука в −X). Из неё строятся 11 коробок. Порядок поворотов тот же, что у игры
 * и player-animation-lib, поэтому позы и эмоции списываются с клиента без подгонки.
 */
public record ModelPose(Root root, Bone head, Bone torso, Bone rightArm, Bone leftArm, Bone rightLeg, Bone leftLeg) {

    /** Часть модели: крепление (пиксели), углы (радианы), ось и угол сгиба посередине (bendy-lib). */
    public record Bone(double x, double y, double z, double xRot, double yRot, double zRot, double bendAxis, double bend) {
        static Bone at(double x, double y, double z) {
            return new Bone(x, y, z, 0, 0, 0, 0, 0);
        }

        Bone rot(double xr, double yr, double zr) {
            return new Bone(x, y, z, xr, yr, zr, bendAxis, bend);
        }
    }

    /** Сдвиг (блоки: вправо, вверх, назад) и поворот всего тела вокруг высоты 0,7, сгиб верхней половины (эмоции). */
    public record Root(double x, double y, double z, double xRot, double yRot, double zRot, double bendAxis, double bend) {
        static final Root NONE = new Root(0, 0, 0, 0, 0, 0, 0, 0);
    }

    private static final double ROOT_PIVOT = 0.7;

    public static ModelPose standing(double headYaw, double headPitch) {
        return new ModelPose(Root.NONE,
                Bone.at(0, 0, 0).rot(headPitch, headYaw, 0),
                Bone.at(0, 0, 0),
                Bone.at(-5, 2, 0), Bone.at(5, 2, 0),
                Bone.at(-1.9, 12, 0), Bone.at(1.9, 12, 0));
    }

    ModelPose crouching() {
        return new ModelPose(root,
                new Bone(0, 4.2, 0, head.xRot, head.yRot, 0, 0, 0),
                Bone.at(0, 3.2, 0).rot(0.5, 0, 0),
                Bone.at(-5, 5.2, 0).rot(0.4, 0, 0), Bone.at(5, 5.2, 0).rot(0.4, 0, 0),
                Bone.at(-1.9, 12.2, 4), Bone.at(1.9, 12.2, 4));
    }

    ModelPose riding() {
        return new ModelPose(root, head, torso,
                rightArm.rot(-Math.PI / 5, 0, 0), leftArm.rot(-Math.PI / 5, 0, 0),
                rightLeg.rot(-1.4137167, Math.PI / 10, 0.07853982), leftLeg.rot(-1.4137167, -Math.PI / 10, -0.07853982));
    }

    /**
     * Ружьё в руках: у TaCZ обе руки вытянуты вперёд и следуют за взглядом (прицеливание поднимает их чуть выше),
     * присед и сиденье этих углов не меняют.
     */
    ModelPose withWeapon(boolean aiming) {
        double pitch = (aiming ? -1.6 : -1.4) + head.xRot;
        return new ModelPose(root, head, torso,
                rightArm.rot(pitch, (aiming ? -0.35 : -0.3) + head.yRot, 0),
                leftArm.rot(pitch, 0.8 + head.yRot, 0),
                rightLeg, leftLeg);
    }

    /** Ползком и вплавь руки вытянуты за голову. */
    ModelPose armsForwardProne() {
        return new ModelPose(root, head, torso, rightArm.rot(Math.PI, 0, 0), leftArm.rot(Math.PI, 0, 0), rightLeg, leftLeg);
    }

    /**
     * 11 коробок в мире.
     * @param u        блоков в пикселе модели
     * @param legPadPx запас глубины ног на бегу, пиксели
     */
    BodySkeleton build(double px, double py, double pz, float bodyYaw, double u, double legPadPx, int mask, PoseKind kind) {
        Affine m = Affine.IDENTITY.translate(px, py, pz).rotate(1, Math.PI - Math.toRadians(bodyYaw));
        if (root != Root.NONE) {
            m = m.translate(root.x, root.y + ROOT_PIVOT, root.z)
                    .rotate(2, root.zRot).rotate(1, root.yRot).rotate(0, root.xRot)
                    .translate(0, -ROOT_PIVOT, 0);
        }
        // LivingEntityRenderer: scale(−1, −1, 1), ступни модели на 24 пикселя ниже её нуля.
        m = m.flipXY().scaled(u).translate(0, -24, 0);
        Affine upper = root.bend == 0 ? m : m.bend(0, 6, 0, -root.bendAxis, root.bend);

        Obb[] out = new Obb[SkeletonBox.COUNT];
        out[SkeletonBox.HEAD.ordinal()] = part(upper, head).box(0, -4, 0, 4, 4, 4, u);

        // Торс гнётся верхней половиной; сгиб «body» складывается со своим, как в AnimationApplier.
        Affine t = part(m, torso);
        double axis = torso.bendAxis + root.bendAxis, bend = torso.bend + root.bend;
        Affine chest = bend == 0 ? t : t.bend(0, 6, 0, -axis, bend);
        out[SkeletonBox.CHEST.ordinal()] = chest.box(0, 3.5, 0, 4, 3.5, 2, u);
        out[SkeletonBox.ABDOMEN.ordinal()] = t.box(0, 9.5, 0, 4, 2.5, 2, u);

        limb(out, upper, rightArm, -1, -2, 3, 4, 10, 2, u, SkeletonBox.RIGHT_UPPER_ARM, SkeletonBox.RIGHT_LOWER_ARM);
        limb(out, upper, leftArm, 1, -2, 3, 4, 10, 2, u, SkeletonBox.LEFT_UPPER_ARM, SkeletonBox.LEFT_LOWER_ARM);
        double depth = 2 + legPadPx;
        limb(out, m, rightLeg, 0, 0, 6, 6, 12, depth, u, SkeletonBox.RIGHT_UPPER_LEG, SkeletonBox.RIGHT_LOWER_LEG);
        limb(out, m, leftLeg, 0, 0, 6, 6, 12, depth, u, SkeletonBox.LEFT_UPPER_LEG, SkeletonBox.LEFT_LOWER_LEG);
        return new BodySkeleton(out, mask, kind);
    }

    private static Affine part(Affine m, Bone b) {
        return m.translate(b.x, b.y, b.z).rotate(2, b.zRot).rotate(1, b.yRot).rotate(0, b.xRot);
    }

    /** Конечность от {@code top} до {@code bottom}: делится на две коробки в {@code split}, гнётся вокруг {@code joint}. */
    private static void limb(Obb[] out, Affine parent, Bone b, double cx, double top, double split, double joint, double bottom,
                             double halfDepth, double u, SkeletonBox upperBox, SkeletonBox lowerBox) {
        Affine up = part(parent, b);
        Affine low = b.bend == 0 ? up : up.bend(cx, joint, 0, b.bendAxis, b.bend);
        out[upperBox.ordinal()] = up.box(cx, (top + split) / 2, 0, 2, (split - top) / 2, halfDepth, u);
        out[lowerBox.ordinal()] = low.box(cx, (split + bottom) / 2, 0, 2, (bottom - split) / 2, halfDepth, u);
    }

    /** Поворот с переносом; операции дописываются справа, как в {@code PoseStack}. Столбцы a, b, c — оси X, Y, Z. */
    private record Affine(double ax, double ay, double az, double bx, double by, double bz,
                          double cx, double cy, double cz, double tx, double ty, double tz, double k) {
        static final Affine IDENTITY = new Affine(1, 0, 0, 0, 1, 0, 0, 0, 1, 0, 0, 0, 1);

        Affine translate(double x, double y, double z) {
            return new Affine(ax, ay, az, bx, by, bz, cx, cy, cz,
                    tx + k * (ax * x + bx * y + cx * z), ty + k * (ay * x + by * y + cy * z), tz + k * (az * x + bz * y + cz * z), k);
        }

        Affine scaled(double f) {
            return new Affine(ax, ay, az, bx, by, bz, cx, cy, cz, tx, ty, tz, k * f);
        }

        Affine flipXY() {
            return new Affine(-ax, -ay, -az, -bx, -by, -bz, cx, cy, cz, tx, ty, tz, k);
        }

        /** Поворот вокруг оси 0 — X, 1 — Y, 2 — Z. */
        Affine rotate(int axis, double rad) {
            return rad == 0 ? this : rotate(axis == 0 ? 1 : 0, axis == 1 ? 1 : 0, axis == 2 ? 1 : 0, rad);
        }

        /** Поворот вокруг единичной оси (формула Родрига). */
        Affine rotate(double x, double y, double z, double rad) {
            double c = Math.cos(rad), s = Math.sin(rad), q = 1 - c;
            double m00 = c + x * x * q, m01 = x * y * q - z * s, m02 = x * z * q + y * s;
            double m10 = y * x * q + z * s, m11 = c + y * y * q, m12 = y * z * q - x * s;
            double m20 = z * x * q - y * s, m21 = z * y * q + x * s, m22 = c + z * z * q;
            return new Affine(
                    ax * m00 + bx * m10 + cx * m20, ay * m00 + by * m10 + cy * m20, az * m00 + bz * m10 + cz * m20,
                    ax * m01 + bx * m11 + cx * m21, ay * m01 + by * m11 + cy * m21, az * m01 + bz * m11 + cz * m21,
                    ax * m02 + bx * m12 + cx * m22, ay * m02 + by * m12 + cy * m22, az * m02 + bz * m12 + cz * m22,
                    tx, ty, tz, k);
        }

        /** Сгиб вокруг точки: ось лежит поперёк кости, {@code axis} — её поворот от X к Z. */
        Affine bend(double x, double y, double z, double axis, double rad) {
            return translate(x, y, z).rotate(Math.cos(axis), 0, Math.sin(axis), rad).translate(-x, -y, -z);
        }

        /** Коробка с центром в точке модели. Правый бок, верх и перёд тела — это −X, −Y и −Z модели. */
        Obb box(double x, double y, double z, double hx, double hy, double hz, double u) {
            Affine c = translate(x, y, z);
            return new Obb(c.tx, c.ty, c.tz, -ax, -ay, -az, -bx, -by, -bz, -cx, -cy, -cz, hx * u, hy * u, hz * u);
        }
    }
}
