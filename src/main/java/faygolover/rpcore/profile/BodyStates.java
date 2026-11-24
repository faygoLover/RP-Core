package faygolover.rpcore.profile;

import faygolover.rpcore.CoreConfig;
import faygolover.rpcore.api.BodyNorms;
import faygolover.rpcore.api.RpCoreAPI;
import faygolover.rpcore.api.data.PersistentTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;

/**
 * Память о состоянии тела игрока для гистерезиса {@link BodyNorms#state(faygolover.rpcore.api.BodyProfile, double, double,
 * BodyNorms.BodyState, double, double)}: раздел {@code rpcore_body} в постоянных данных игрока, переживает смерть
 * (тело то же). Только сервер; на клиенте — состояние без памяти. Вход — {@link RpCoreAPI#bodyState}.
 */
public final class BodyStates {
    private BodyStates() {}

    private static final String KEY = "state";
    private static PersistentTag data;

    /** Зарегистрировать раздел. Конструктор мода. */
    public static void register() {
        data = PersistentTag.of("rpcore_body").cloneAll().register();
    }

    public static BodyNorms.BodyState state(Player player, double weightKg, double fatPercent) {
        if (!Double.isFinite(weightKg) || !Double.isFinite(fatPercent)) return BodyNorms.BodyState.NORMAL;
        var profile = RpCoreAPI.profile(player);
        if (data == null || player.level().isClientSide) return BodyNorms.state(profile, weightKg, fatPercent);
        CompoundTag t = data.of(player);
        BodyNorms.BodyState prev = parse(t.getString(KEY));
        BodyNorms.BodyState s = BodyNorms.state(profile, weightKg, fatPercent, prev, fatMargin(), bmiMargin());
        if (s != prev) t.putString(KEY, s.name());
        return s;
    }

    private static BodyNorms.BodyState parse(String name) {
        for (BodyNorms.BodyState s : BodyNorms.BodyState.values()) if (s.name().equals(name)) return s;
        return null;
    }

    private static double fatMargin() {
        try {
            return CoreConfig.BODY_HYSTERESIS_FAT.get();
        } catch (IllegalStateException e) {
            return 1.0;
        }
    }

    private static double bmiMargin() {
        try {
            return CoreConfig.BODY_HYSTERESIS_BMI.get();
        } catch (IllegalStateException e) {
            return 0.3;
        }
    }
}
