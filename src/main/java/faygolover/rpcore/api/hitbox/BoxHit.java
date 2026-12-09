package faygolover.rpcore.api.hitbox;

import net.minecraft.world.phys.Vec3;

/**
 * Результат пересечения луча с одной коробкой скелета ({@link Obb}).
 * Локальные координаты нормированы к {@code [-1..+1]}:
 * {@code localX > 0} — правая сторона тела, {@code localY > 0} — верх коробки, {@code localZ > 0} — передняя грань (лицо/грудь).
 * @since 0.17.11
 */
public record BoxHit(
        SkeletonBox box,
        String zoneId,
        double entryT,
        double exitT,
        Vec3 worldHit,
        double localX,
        double localY,
        double localZ,
        double outLocalX,
        double outLocalY,
        double outLocalZ,
        Obb.Face face,
        double cosIncidence,
        double chordPixels,
        boolean marginHit,
        boolean neckHit
) {}
