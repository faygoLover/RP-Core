package faygolover.rpcore.api.client;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import javax.annotation.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiFunction;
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
 *         ctx -> ctx.admin() ? ctx.target() != null : ClientPara.visible(),
 *         (parent, ctx) -> new ParaScreen(parent, ctx)));     // в FMLClientSetupEvent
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
     * @param admin      окно ведущего про игрока ({@code /rpperks admin <ник>}, в том числе про себя)
     * @param target     про кого окно ведущего (0.17.6); null — окно игрока про себя
     * @param targetName ник того же игрока (0.17.6); пусто — окно игрока про себя
     */
    public record Context(boolean admin, @Nullable UUID target, String targetName) {
        public Context {
            Objects.requireNonNull(targetName);
        }

        /** Окно игрока про себя ({@code admin = false}) или ведущего без цели — как до 0.17.6. */
        public Context(boolean admin) {
            this(admin, null, "");
        }
    }

    /**
     * Вкладка.
     *
     * @param id      уникальный id (обычно {@code modid:имя}); повторная регистрация с тем же id заменяет прежнюю
     * @param title   подпись кнопки
     * @param visible показывать ли кнопку в этом окне
     * @param openIn  экран вкладки; аргументы — окно персонажа, в которое вернуть по «назад», и то же окно, что
     *                спрашивали в {@code visible} (0.17.6)
     */
    public record Tab(String id, Supplier<Component> title, Predicate<Context> visible,
                      BiFunction<Screen, Context, Screen> openIn) {
        public Tab {
            Objects.requireNonNull(id);
            Objects.requireNonNull(title);
            Objects.requireNonNull(visible);
            Objects.requireNonNull(openIn);
        }

        /** Вкладка, которой окно ведущего не нужно (как до 0.17.6). */
        public Tab(String id, Supplier<Component> title, Predicate<Context> visible, Function<Screen, Screen> open) {
            this(id, title, visible, (parent, ctx) -> open.apply(parent));
        }

        /** Экран вкладки для окна игрока про себя (как до 0.17.6). Окну ведущего — {@link #openIn}. */
        public Function<Screen, Screen> open() {
            return parent -> openIn.apply(parent, new Context(false));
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
