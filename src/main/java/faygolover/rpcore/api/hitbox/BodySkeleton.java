package faygolover.rpcore.api.hitbox;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Снимок из 11 ориентированных коробок ({@link Obb}) тела в конкретный момент времени.
 * Отрезанные части тела без протеза выключаются битовой маской {@link #activeMask} и пропускают пули.
 * @since 0.17.11
 */
public final class BodySkeleton {
    private final Obb[] boxes;
    private final int activeMask;
    private final PoseKind poseKind;

    public BodySkeleton(Obb[] boxes, int activeMask, PoseKind poseKind) {
        if (boxes.length != SkeletonBox.COUNT) throw new IllegalArgumentException("Expected 11 boxes");
        this.boxes = boxes;
        this.activeMask = activeMask;
        this.poseKind = poseKind;
    }

    public Obb box(SkeletonBox part) {
        return boxes[part.ordinal()];
    }

    public boolean isActive(SkeletonBox part) {
        return (activeMask & part.bit()) != 0 && boxes[part.ordinal()] != null;
    }

    public int activeMask() {
        return activeMask;
    }

    public PoseKind poseKind() {
        return poseKind;
    }

    /** Общий охватывающий мировой AABB всех активных коробок с запасом {@code marginBlocks}. */
    public AABB bounds(double marginBlocks) {
        double minX = Double.POSITIVE_INFINITY, minY = Double.POSITIVE_INFINITY, minZ = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY, maxZ = Double.NEGATIVE_INFINITY;
        boolean any = false;
        for (SkeletonBox b : SkeletonBox.VALUES) {
            if (!isActive(b)) continue;
            AABB a = boxes[b.ordinal()].bounds(marginBlocks);
            if (a.minX < minX) minX = a.minX;
            if (a.minY < minY) minY = a.minY;
            if (a.minZ < minZ) minZ = a.minZ;
            if (a.maxX > maxX) maxX = a.maxX;
            if (a.maxY > maxY) maxY = a.maxY;
            if (a.maxZ > maxZ) maxZ = a.maxZ;
            any = true;
        }
        return any ? new AABB(minX, minY, minZ, maxX, maxY, maxZ) : new AABB(0, 0, 0, 0, 0, 0);
    }

    /** Минимальный квадрат расстояния от мировой точки до любой активной коробки скелета. */
    public double distanceToSqr(Vec3 point) {
        double best = Double.POSITIVE_INFINITY;
        for (SkeletonBox b : SkeletonBox.VALUES) {
            if (!isActive(b)) continue;
            double d = boxes[b.ordinal()].distanceToSqr(point);
            if (d < best) best = d;
        }
        return best;
    }

    /** Ближайшая к мировой точке активная коробка (запасной выбор, если точка пришла без луча). */
    public SkeletonBox closestBox(Vec3 point) {
        SkeletonBox bestBox = SkeletonBox.CHEST;
        double best = Double.POSITIVE_INFINITY;
        for (SkeletonBox b : SkeletonBox.VALUES) {
            if (!isActive(b)) continue;
            double d = boxes[b.ordinal()].distanceToSqr(point);
            if (d < best) {
                best = d;
                bestBox = b;
            }
        }
        return bestBox;
    }

    /**
     * Первое пересечение отрезка {@code [from, to]} со скелетом.
     * Прямое попадание в саму коробку всегда приоритетнее попадания в краевой запас {@code marginBlocks}.
     */
    @Nullable
    public BoxHit traceFirst(Vec3 from, Vec3 to, double marginBlocks) {
        AABB broad = bounds(marginBlocks + 0.05);
        if (!intersectsBroad(broad, from, to)) return null;

        BoxHit bestExact = null;
        for (SkeletonBox b : SkeletonBox.VALUES) {
            if (!isActive(b)) continue;
            BoxHit h = boxes[b.ordinal()].trace(b, from, to, 0.0, true);
            if (h != null && (bestExact == null || h.entryT() < bestExact.entryT())) bestExact = h;
        }
        if (bestExact != null || marginBlocks <= 1e-6) return bestExact;

        BoxHit bestMargin = null;
        for (SkeletonBox b : SkeletonBox.VALUES) {
            if (!isActive(b)) continue;
            BoxHit h = boxes[b.ordinal()].trace(b, from, to, marginBlocks, false);
            if (h != null && (bestMargin == null || h.entryT() < bestMargin.entryT())) bestMargin = h;
        }
        return bestMargin;
    }

    /** Все пробитые лучом активные коробки по порядку входа вдоль луча (для сквозного канала пули). */
    public List<BoxHit> traceAll(Vec3 from, Vec3 to, double marginBlocks) {
        AABB broad = bounds(marginBlocks + 0.05);
        if (!intersectsBroad(broad, from, to)) return List.of();

        List<BoxHit> hits = new ArrayList<>(4);
        for (SkeletonBox b : SkeletonBox.VALUES) {
            if (!isActive(b)) continue;
            BoxHit h = boxes[b.ordinal()].trace(b, from, to, 0.0, true);
            if (h != null) hits.add(h);
        }
        if (hits.isEmpty() && marginBlocks > 1e-6) {
            BoxHit m = traceFirst(from, to, marginBlocks);
            if (m != null) return List.of(m);
        }
        hits.sort(Comparator.comparingDouble(BoxHit::entryT));
        return hits;
    }

    private static boolean intersectsBroad(AABB box, Vec3 from, Vec3 to) {
        return box.contains(from) || box.contains(to) || box.clip(from, to).isPresent();
    }
}
