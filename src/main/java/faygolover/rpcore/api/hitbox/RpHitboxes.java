package faygolover.rpcore.api.hitbox;

import faygolover.rpcore.hitbox.SkeletonHistory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Точка входа анатомического скелета из 11 коробок ({@link BodySkeleton}) и его секундной истории для лаг-компенсации.
 * <p>
 * Пример:
 * <pre>{@code
 * BodySkeleton sk = RpHitboxes.rewound(target, shooterPingMs);
 * BoxHit hit = sk.traceFirst(bulletStart, bulletEnd, Obb.PIXEL);
 * }</pre>
 * @since 0.17.11
 */
public final class RpHitboxes {
    private RpHitboxes() {}

    /** Ведётся ли для этой сущности 11-боксовый скелет (игроки, тела вышедших, трупы, человекоподобные NPC). */
    public static boolean handles(LivingEntity entity) {
        return SkeletonHistory.handles(entity);
    }

    /** Построить скелет сущности в её текущем положении (подходит и для сервера, и для клиентской отрисовки). */
    public static BodySkeleton current(LivingEntity entity) {
        return SkeletonHistory.current(entity);
    }

    /**
     * Достать интерполированный скелет сущности {@code rewindMs} миллисекунд назад из серверного буфера истории
     * (для синхронизации с пингом стрелка). На клиенте или при отсутствии истории возвращает {@link #current}.
     */
    public static BodySkeleton rewound(LivingEntity entity, long rewindMs) {
        return SkeletonHistory.rewound(entity, rewindMs);
    }

    /**
     * Найти в серверном буфере за последние {@code maxRewindMs} мс снимок скелета, ближайший к мировой точке {@code point}
     * (когда сама точка попадания уже вычислена чужим модом с лаг-компенсацией).
     */
    public static BodySkeleton closestToPoint(LivingEntity entity, Vec3 point, long maxRewindMs) {
        return SkeletonHistory.closestToPoint(entity, point, maxRewindMs);
    }
}
