package faygolover.rpcore.api;

import net.minecraft.world.entity.player.Player;

/**
 * Правила тела игрока: чего с ним не случается и во сколько раз он живучее (RP Boss — пресет босса). Поставщиков может
 * быть несколько, читает мод тела (RP Medicine), выносливости и психики. Направление обратное {@link BodyProvider}.
 * Регистрирует — {@link RpCoreAPI#registerBodyRules}. Сервер.
 * @since 0.17.0
 */
public interface BodyRulesProvider {
    /** Запрещено ли правило {@code rule} (id из {@link RpIds#BODY_RULES}). */
    default boolean forbids(Player player, String rule) {
        return false;
    }

    /** Множитель живучести: 1 — как обычно, 2 — каждое попадание весит вдвое меньше. */
    default double toughness(Player player) {
        return 1.0;
    }
}
