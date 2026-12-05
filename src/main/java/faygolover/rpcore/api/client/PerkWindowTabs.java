package faygolover.rpcore.api.client;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Розетка «внешняя вкладка окна перков» (клиент). Мод регистрирует вкладку, окно персонажа (сейчас — RP Perks)
 * рисует её кнопку рядом со своими вкладками; нажатие открывает экран мода, «назад» с него возвращает в окно.
 * Без окна персонажа вкладки просто никто не покажет — мод сам решает, как открыть свой экран.
 * <pre>{@code
 * PerkWindowTabs.register(new PerkWindowTabs.Tab("rpparanormal:para",
 *         () -> Component.translatable("rpparanormal.tab"),
 *         ctx -> !ctx.admin() && ClientPara.visible(),
 *         parent -> new ParaScreen(parent)));     // в FMLClientSetupEvent
 * }</pre>
 * Только клиент: класс ссылается на {@link Screen}.
 *
 * @since 0.17.3
 */
public final class PerkWindowTabs {
    private PerkWindowTabs() {}

    /**
     * Для какого окна спрашивают.
     *
     * @param admin окно ведущего про другого игрока
     */
    public record Context(boolean admin) {}

    /**
     * Вкладка.
     *
     * @param id      уникальный id (обычно {@code modid:имя}); повторная регистрация с тем же id заменяет прежнюю
     * @param title   подпись кнопки
     * @param visible показывать ли кнопку в этом окне
     * @param open    экран вкладки; аргумент — окно персонажа, в которое вернуть по «назад»
     */
    public record Tab(String id, Supplier<Component> title, Predicate<Context> visible, Function<Screen, Screen> open) {
        public Tab {
            Objects.requireNonNull(id);
            Objects.requireNonNull(title);
            Objects.requireNonNull(visible);
            Objects.requireNonNull(open);
        }
    }

    private static final List<Tab> TABS = new CopyOnWriteArrayList<>();

    public static void register(Tab tab) {
        TABS.removeIf(t -> t.id().equals(tab.id()));
        TABS.add(tab);
    }

    /** Вкладки, видимые в этом окне, в порядке регистрации. Ошибка мода в {@code visible} вкладку прячет. */
    public static List<Tab> visible(Context ctx) {
        return TABS.stream().filter(t -> {
            try {
                return t.visible().test(ctx);
            } catch (RuntimeException e) {
                return false;
            }
        }).toList();
    }
}
