package faygolover.rpcore.api;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * Сущность-труп чужого мода, которую мод тела может осмотреть, как своё тело (RP Boss). Реализует сама сущность.
 * Снимок делает {@link BodyProvider#corpseSnapshot}, сущность его только хранит и сохраняет, внутрь не смотрит.
 *
 * @since 0.17.9
 */
public interface ExaminableBody {
    /** Есть ли что осматривать. Клиент и сервер: сущность синхронизирует это сама. */
    boolean canExamine();

    /** Снимок тела или null. Сервер. */
    @Nullable
    CompoundTag bodySnapshot();

    /** Тело изменилось при осмотре (сняли жгут, достали пулю). Сервер. */
    void setBodySnapshot(CompoundTag snapshot);

    /** Кнопка «Обыскать» в панели осмотра: открыть свой инвентарь трупа. Сервер. */
    void openLoot(ServerPlayer by);
}
