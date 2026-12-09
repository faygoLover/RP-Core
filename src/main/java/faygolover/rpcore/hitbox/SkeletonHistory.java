package faygolover.rpcore.hitbox;

import faygolover.rpcore.api.BodyProvider;
import faygolover.rpcore.api.RpCoreAPI;
import faygolover.rpcore.api.hitbox.BodySkeleton;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;

import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Кольцевой буфер серверных снимков поз ({@link SkeletonPoses.Snapshot}) за последние ~1,25 секунды (25 тиков)
 * для согласования с лаг-компенсацией пули (TaCZ {@code ServerHitboxLatencyFix}).
 */
public final class SkeletonHistory {
    private SkeletonHistory() {}

    private static final int CAPACITY = 25;
    private static final long STALE_MS = 3000L;

    private static final class Ring {
        final SkeletonPoses.Snapshot[] buf = new SkeletonPoses.Snapshot[CAPACITY];
        int head = 0;
        int size = 0;
        long lastWriteMs = 0L;

        synchronized void push(SkeletonPoses.Snapshot s) {
            buf[head] = s;
            head = (head + 1) % CAPACITY;
            if (size < CAPACITY) size++;
            lastWriteMs = s.timeMs();
        }

        synchronized SkeletonPoses.Snapshot atTime(long targetMs) {
            if (size == 0) return null;
            int newestIdx = (head - 1 + CAPACITY) % CAPACITY;
            SkeletonPoses.Snapshot newest = buf[newestIdx];
            if (targetMs >= newest.timeMs() || size == 1) return newest;

            SkeletonPoses.Snapshot newer = newest;
            for (int i = 1; i < size; i++) {
                int idx = (head - 1 - i + CAPACITY) % CAPACITY;
                SkeletonPoses.Snapshot older = buf[idx];
                if (older.timeMs() <= targetMs) {
                    long span = newer.timeMs() - older.timeMs();
                    if (span <= 0) return older;
                    double alpha = (targetMs - older.timeMs()) / (double) span;
                    return older.lerp(newer, alpha);
                }
                newer = older;
            }
            return newer;
        }

        synchronized BodySkeleton closestToPoint(Vec3 point, long minTimeMs) {
            if (size == 0) return null;
            BodySkeleton best = null;
            double bestDist = Double.POSITIVE_INFINITY;
            for (int i = 0; i < size; i++) {
                int idx = (head - 1 - i + CAPACITY) % CAPACITY;
                SkeletonPoses.Snapshot snap = buf[idx];
                if (snap.timeMs() < minTimeMs && best != null) break;
                BodySkeleton sk = SkeletonPoses.build(snap);
                double d = sk.distanceToSqr(point);
                if (d < bestDist) {
                    bestDist = d;
                    best = sk;
                    if (d <= 1e-6) break;
                }
            }
            return best;
        }
    }

    private static final Map<Integer, Ring> RINGS = new ConcurrentHashMap<>();
    /** Тела и прочие не-игроки со скелетом, которые сейчас в мире: чтобы не перебирать всех сущностей каждый тик. */
    private static final Set<LivingEntity> BODIES = ConcurrentHashMap.newKeySet();

    public static boolean handles(LivingEntity entity) {
        BodyProvider bp = RpCoreAPI.body();
        if (bp != null) return bp.skeletonHandles(entity);
        return entity instanceof Player;
    }

    public static BodySkeleton current(LivingEntity entity) {
        return SkeletonPoses.build(SkeletonPoses.capture(entity, System.currentTimeMillis()));
    }

    public static BodySkeleton rewound(LivingEntity entity, long rewindMs) {
        if (rewindMs <= 0 || entity.level().isClientSide) return current(entity);
        Ring ring = RINGS.get(entity.getId());
        if (ring == null) return current(entity);
        long targetMs = System.currentTimeMillis() - Math.min(rewindMs, 1100L);
        SkeletonPoses.Snapshot snap = ring.atTime(targetMs);
        return snap != null ? SkeletonPoses.build(snap) : current(entity);
    }

    public static BodySkeleton closestToPoint(LivingEntity entity, Vec3 worldPoint, long maxRewindMs) {
        if (maxRewindMs <= 0 || entity.level().isClientSide) return current(entity);
        Ring ring = RINGS.get(entity.getId());
        if (ring == null) return current(entity);
        long minTimeMs = System.currentTimeMillis() - Math.min(maxRewindMs, 1100L);
        BodySkeleton found = ring.closestToPoint(worldPoint, minTimeMs);
        return found != null ? found : current(entity);
    }

    /** Конец серверного тика: записать снимки игроков и отслеживаемых тел. */
    public static void onServerTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        MinecraftServer server = e.getServer();
        long nowMs = System.currentTimeMillis();
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (!sp.isSpectator() && sp.isAlive()) record(sp, nowMs);
        }
        for (LivingEntity body : BODIES) {
            if (body.isAlive()) record(body, nowMs);
        }
        if (server.getTickCount() % 40 == 0 && !RINGS.isEmpty()) {
            Iterator<Map.Entry<Integer, Ring>> it = RINGS.entrySet().iterator();
            while (it.hasNext()) {
                if (nowMs - it.next().getValue().lastWriteMs > STALE_MS) it.remove();
            }
        }
    }

    private static void record(LivingEntity entity, long nowMs) {
        RINGS.computeIfAbsent(entity.getId(), k -> new Ring()).push(SkeletonPoses.capture(entity, nowMs));
    }

    public static void onJoin(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide || !(e.getEntity() instanceof LivingEntity le) || le instanceof Player) return;
        if (handles(le)) BODIES.add(le);
    }

    public static void onLeave(EntityLeaveLevelEvent e) {
        if (!e.getLevel().isClientSide && e.getEntity() instanceof LivingEntity le) BODIES.remove(le);
    }

    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        RINGS.remove(e.getEntity().getId());
    }

    public static void onServerStopped(ServerStoppedEvent e) {
        RINGS.clear();
        BODIES.clear();
    }
}
