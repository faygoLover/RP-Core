package faygolover.rpcore.api;

import net.minecraft.network.chat.Component;

/**
 * Сущность-труп, которую можно подобрать пустой в мешок для трупов (RP Medicine) и выложить обратно на землю.
 * Реализует сама сущность ({@code rpmedicine:corpse}, {@code rpboss:corpse}). Сервер.
 *
 * @since 0.17.10
 */
public interface BaggableBody {
    /** Можно ли сейчас упаковать (инвентарь, броня и Curios пусты, тело не на крюке и т. п.). */
    boolean canBag();

    /** Подпись тела в подсказке заполненного мешка. */
    Component bagLabel();

    /** Убрать сущность из мира после упаковки в мешок (без выпадения вещей). */
    void onBagged();
}
