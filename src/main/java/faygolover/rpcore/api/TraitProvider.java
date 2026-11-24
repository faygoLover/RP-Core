package faygolover.rpcore.api;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * Источник навыков и черт игрока. Регистрирует мод, который их ведёт (сейчас — RP Perks).
 * Методы вызываются и на сервере, и на клиенте: источник сам решает, откуда брать данные
 * (на клиенте — из синхронизированной копии).
 */
public interface TraitProvider {
    /** Ведёт ли источник этот навык (тогда у навыка есть уровни). */
    default boolean managesSkill(ResourceLocation skill) {
        return false;
    }

    /**
     * Действующий уровень навыка, 0–10, целый (округлённый {@link #skillValue}). Вызывается, только если
     * {@link #managesSkill} вернул true.
     */
    default int skill(Player player, ResourceLocation skill) {
        return 0;
    }

    /**
     * Действующий уровень, дробный, 0–10: наработанный с временными поправками (потеря мышц, потолки состояния
     * тела). По умолчанию — {@link #skill}.
     * @since 0.16.0
     */
    default double skillValue(Player player, ResourceLocation skill) {
        return skill(player, skill);
    }

    /**
     * Наработанный уровень без временных поправок, 0–10. Его меняют опыт, ГМ, перки; временные поправки — нет.
     * По умолчанию — {@link #skill}.
     * @since 0.16.0
     */
    default int skillBase(Player player, ResourceLocation skill) {
        return skill(player, skill);
    }

    /**
     * Выставить уровень (команда ГМа): меняется наработанный уровень ({@link #skillBase}), дальше навык растёт сам;
     * {@code level < 0} — вернуть к стартовому. false — не умеет.
     */
    default boolean setSkill(Player player, ResourceLocation skill, int level) {
        return false;
    }

    /**
     * Точный прогресс: уровень + доля опыта до следующего (3,4567 — третий уровень и 45,67 %); NaN — не умеет.
     * @since 0.12.0
     */
    default double skillProgress(Player player, ResourceLocation skill) {
        return Double.NaN;
    }

    /**
     * ГМ: прибавить или отнять уровни поверх наработанного, можно дробно (0,1 — 10 % уровня). false — не умеет.
     * @since 0.12.0
     */
    default boolean addSkill(Player player, ResourceLocation skill, double levels) {
        return false;
    }

    /**
     * Практика навыка (рост навыков): мод, где навык применяется, сообщает «сколько сделано». Сколько из этого
     * станет опытом — решает источник (настройки роста, перки). Вызывается на сервере.
     */
    default void practice(Player player, ResourceLocation skill, double amount) {}

    /**
     * Прямой опыт навыка: ровно {@code xp} опыта (до множителей таланта, особенностей, боли), без пересчёта «практики»
     * (например, «за 100 выносливости»). Так спорт даёт опыт за каждый повтор. Сервер.
     * @since 0.5.0
     */
    default void grantXp(Player player, ResourceLocation skill, double xp) {}

    /** Есть ли у игрока черта. */
    default boolean hasTrait(Player player, ResourceLocation trait) {
        return false;
    }

    /**
     * Выдать знание — служебную черту, которую игрок получает в игре (прочитал записи, прошёл обучение).
     * 1 — выдано, 0 — уже было, −1 — этот мод такого знания не ведёт. Зовут через {@link RpCoreAPI#grantKnowledge}.
     * Имя не «grantKnowledge» нарочно: у RP Perks до 2.11 есть свой статический метод с таким именем. @since 0.15.0
     */
    default int teach(net.minecraft.server.level.ServerPlayer player, ResourceLocation trait) {
        return -1;
    }
}
