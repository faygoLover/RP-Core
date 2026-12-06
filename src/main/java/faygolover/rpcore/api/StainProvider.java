package faygolover.rpcore.api;

import net.minecraft.server.level.ServerLevel;

/**
 * Розетка «оставить пятно»: кровь, рвота и прочее на полу. Поставщик — RP Pollution. Без поставщика ответ «не умею»
 * (false): мод-потребитель делает по-старому (например, сущность рвоты Medicine). Виды — {@link RpIds#STAIN_BLOOD} и др.
 * Регистрирует — {@link RpCoreAPI#registerStains}. Сервер, главный поток.
 * @since 0.17.0
 */
@FunctionalInterface
public interface StainProvider {
    /** {@code amount} — сила 0–1, {@code radius} — радиус в блоках. Пятно легло — true. */
    boolean stain(ServerLevel level, double x, double y, double z, String kind, float amount, float radius);

    /**
     * Есть ли на полу у точки пятно вида {@code kind}, хоть краем ближе {@code radius} блоков (следы ног не считаются).
     * Не умеет — false. @since 0.17.8
     */
    default boolean stained(ServerLevel level, double x, double y, double z, String kind, double radius) {
        return false;
    }
}
