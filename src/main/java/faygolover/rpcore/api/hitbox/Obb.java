package faygolover.rpcore.api.hitbox;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Ориентированная коробка (OBB) части тела в мировых координатах.
 * Оси {@code right}, {@code up}, {@code forward} единичные и взаимно ортогональные:
 * {@code +X (right)} — правая сторона самого человека, {@code +Y (up)} — снизу вверх вдоль кости,
 * {@code +Z (forward)} — вперёд (лицо, грудь).
 * @since 0.17.11
 */
public final class Obb {
    /** Размер одного модельного пикселя игрока в блоках (1/16 × 0,9375). */
    public static final double PIXEL = 15.0 / 256.0;

    public enum Face {
        FRONT, BACK, RIGHT, LEFT, TOP, BOTTOM
    }

    public final double cx, cy, cz;
    public final double rx, ry, rz;
    public final double ux, uy, uz;
    public final double fx, fy, fz;
    public final double hx, hy, hz;

    public Obb(double cx, double cy, double cz,
               double rx, double ry, double rz,
               double ux, double uy, double uz,
               double fx, double fy, double fz,
               double hx, double hy, double hz) {
        this.cx = cx; this.cy = cy; this.cz = cz;
        this.rx = rx; this.ry = ry; this.rz = rz;
        this.ux = ux; this.uy = uy; this.uz = uz;
        this.fx = fx; this.fy = fy; this.fz = fz;
        this.hx = hx; this.hy = hy; this.hz = hz;
    }

    /** Охватывающий мировой AABB этой коробки с запасом {@code margin}. */
    public AABB bounds(double margin) {
        double ex = Math.abs(rx) * (hx + margin) + Math.abs(ux) * (hy + margin) + Math.abs(fx) * (hz + margin);
        double ey = Math.abs(ry) * (hx + margin) + Math.abs(uy) * (hy + margin) + Math.abs(fy) * (hz + margin);
        double ez = Math.abs(rz) * (hx + margin) + Math.abs(uz) * (hy + margin) + Math.abs(fz) * (hz + margin);
        return new AABB(cx - ex, cy - ey, cz - ez, cx + ex, cy + ey, cz + ez);
    }

    /** Квадрат расстояния от мировой точки до поверхности (или внутренности — 0) этой коробки. */
    public double distanceToSqr(Vec3 p) {
        double px = p.x - cx, py = p.y - cy, pz = p.z - cz;
        double lx = px * rx + py * ry + pz * rz;
        double ly = px * ux + py * uy + pz * uz;
        double lz = px * fx + py * fy + pz * fz;
        double dx = Math.max(0.0, Math.abs(lx) - hx);
        double dy = Math.max(0.0, Math.abs(ly) - hy);
        double dz = Math.max(0.0, Math.abs(lz) - hz);
        return dx * dx + dy * dy + dz * dz;
    }

    /** Восемь вершин коробки в мировых координатах (для отладочной отрисовки). */
    public Vec3[] corners(double margin) {
        double ex = hx + margin, ey = hy + margin, ez = hz + margin;
        Vec3[] out = new Vec3[8];
        int idx = 0;
        for (int sy = -1; sy <= 1; sy += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                for (int sx = -1; sx <= 1; sx += 2) {
                    out[idx++] = toWorld(sx * ex, sy * ey, sz * ez);
                }
            }
        }
        return out;
    }

    public Vec3 toWorld(double lx, double ly, double lz) {
        return new Vec3(
                cx + rx * lx + ux * lx * 0 + ux * ly + fx * lz,
                cy + ry * lx + uy * ly + fy * lz,
                cz + rz * lx + uz * ly + fz * lz);
    }

    /**
     * Пересечение отрезка {@code [from, to]} с коробкой.
     * Если {@code exactOnly == true}, проверяется только сама коробка без запаса;
     * иначе при промахе мимо самой коробки проверяется запас {@code marginBlocks} с привязкой к ближайшей точке тела.
     */
    @Nullable
    public BoxHit trace(SkeletonBox box, Vec3 from, Vec3 to, double marginBlocks, boolean exactOnly) {
        double ox = from.x - cx, oy = from.y - cy, oz = from.z - cz;
        double vx = to.x - from.x, vy = to.y - from.y, vz = to.z - from.z;

        double lox = ox * rx + oy * ry + oz * rz;
        double loy = ox * ux + oy * uy + oz * uz;
        double loz = ox * fx + oy * fy + oz * fz;

        double ldx = vx * rx + vy * ry + vz * rz;
        double ldy = vx * ux + vy * uy + vz * uz;
        double ldz = vx * fx + vy * fy + vz * fz;

        BoxHit exact = slab(box, from, lox, loy, loz, ldx, ldy, ldz, hx, hy, hz, false);
        if (exact != null || exactOnly || marginBlocks <= 1e-6) return exact;
        return slab(box, from, lox, loy, loz, ldx, ldy, ldz,
                hx + marginBlocks, hy + marginBlocks, hz + marginBlocks, true);
    }

    @Nullable
    private BoxHit slab(SkeletonBox box, Vec3 worldFrom,
                        double lox, double loy, double loz,
                        double ldx, double ldy, double ldz,
                        double ex, double ey, double ez, boolean margin) {
        double tMin = 0.0;
        double tMax = 1.0;
        Face hitFace = null;

        // X
        if (Math.abs(ldx) < 1e-9) {
            if (Math.abs(lox) > ex) return null;
        } else {
            double inv = 1.0 / ldx;
            double t1 = (-ex - lox) * inv;
            double t2 = (ex - lox) * inv;
            Face fEntry = ldx > 0 ? Face.LEFT : Face.RIGHT;
            if (t1 > t2) { double tmp = t1; t1 = t2; t2 = tmp; }
            if (t1 > tMin) { tMin = t1; hitFace = fEntry; }
            if (t2 < tMax) tMax = t2;
            if (tMin > tMax) return null;
        }

        // Y
        if (Math.abs(ldy) < 1e-9) {
            if (Math.abs(loy) > ey) return null;
        } else {
            double inv = 1.0 / ldy;
            double t1 = (-ey - loy) * inv;
            double t2 = (ey - loy) * inv;
            Face fEntry = ldy > 0 ? Face.BOTTOM : Face.TOP;
            if (t1 > t2) { double tmp = t1; t1 = t2; t2 = tmp; }
            if (t1 > tMin) { tMin = t1; hitFace = fEntry; }
            if (t2 < tMax) tMax = t2;
            if (tMin > tMax) return null;
        }

        // Z
        if (Math.abs(ldz) < 1e-9) {
            if (Math.abs(loz) > ez) return null;
        } else {
            double inv = 1.0 / ldz;
            double t1 = (-ez - loz) * inv;
            double t2 = (ez - loz) * inv;
            Face fEntry = ldz > 0 ? Face.BACK : Face.FRONT;
            if (t1 > t2) { double tmp = t1; t1 = t2; t2 = tmp; }
            if (t1 > tMin) { tMin = t1; hitFace = fEntry; }
            if (t2 < tMax) tMax = t2;
            if (tMin > tMax) return null;
        }

        double ix = clamp(lox + ldx * tMin, -hx, hx);
        double iy = clamp(loy + ldy * tMin, -hy, hy);
        double iz = clamp(loz + ldz * tMin, -hz, hz);

        double ox = clamp(lox + ldx * tMax, -hx, hx);
        double oy = clamp(loy + ldy * tMax, -hy, hy);
        double oz = clamp(loz + ldz * tMax, -hz, hz);

        if (hitFace == null) {
            // Луч начался уже внутри коробки: грань определяем по ближайшей стенке.
            double dx = hx - Math.abs(ix), dy = hy - Math.abs(iy), dz = hz - Math.abs(iz);
            if (dz <= dx && dz <= dy) hitFace = iz >= 0 ? Face.FRONT : Face.BACK;
            else if (dx <= dy) hitFace = ix >= 0 ? Face.RIGHT : Face.LEFT;
            else hitFace = iy >= 0 ? Face.TOP : Face.BOTTOM;
        }

        double segLen = Math.sqrt(ldx * ldx + ldy * ldy + ldz * ldz);
        double cos = 1.0;
        if (segLen > 1e-9) {
            double comp = switch (hitFace) {
                case FRONT -> -ldz;
                case BACK -> ldz;
                case RIGHT -> -ldx;
                case LEFT -> ldx;
                case TOP -> -ldy;
                case BOTTOM -> ldy;
            };
            cos = clamp(Math.abs(comp) / segLen, 0.05, 1.0);
        }

        double cdx = ox - ix, cdy = oy - iy, cdz = oz - iz;
        double chordBlocks = Math.sqrt(cdx * cdx + cdy * cdy + cdz * cdz);
        double chordPixels = margin && chordBlocks < 1e-4 ? 0.5 : chordBlocks / PIXEL;

        double nx = hx > 1e-6 ? clamp(ix / hx, -1.0, 1.0) : 0.0;
        double ny = hy > 1e-6 ? clamp(iy / hy, -1.0, 1.0) : 0.0;
        double nz = hz > 1e-6 ? clamp(iz / hz, -1.0, 1.0) : 0.0;

        double onx = hx > 1e-6 ? clamp(ox / hx, -1.0, 1.0) : 0.0;
        double ony = hy > 1e-6 ? clamp(oy / hy, -1.0, 1.0) : 0.0;
        double onz = hz > 1e-6 ? clamp(oz / hz, -1.0, 1.0) : 0.0;

        Vec3 worldHit = toWorld(ix, iy, iz);
        return new BoxHit(box, box.zoneId(ny), tMin, tMax, worldHit,
                nx, ny, nz, onx, ony, onz, hitFace, cos, chordPixels, margin, box.isNeck(ny));
    }

    private static double clamp(double v, double lo, double hi) {
        return v < lo ? lo : Math.min(v, hi);
    }
}
