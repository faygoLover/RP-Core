package faygolover.rpcore.api.event;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.Cancelable;
import org.jetbrains.annotations.Nullable;

/**
 * Мод тела собирается уронить игрока в клиническую смерть ({@link Stage#CLINICAL}) или убить совсем
 * ({@link Stage#DEATH}). Отмена: мод тела этого не делает и убирает то, что убивает (клиническая смерть, нокдаун,
 * кровопотеря, смертельные раны); исход дальше ведёт слушатель (RP Boss: оглушение или труп). «Сдаться», {@code /kill}
 * и команды ГМа события не шлют. Сервер, главный поток.
 * @since 0.17.0
 */
@Cancelable
public class RpDeathEvent extends PlayerEvent {
    public enum Stage { CLINICAL, DEATH }

    private final Stage stage;
    @Nullable
    private final DamageSource source;
    private final boolean instant;

    public RpDeathEvent(ServerPlayer player, Stage stage, @Nullable DamageSource source, boolean instant) {
        super(player);
        this.stage = stage;
        this.source = source;
        this.instant = instant;
    }

    public Stage stage() {
        return stage;
    }

    /** Что добило, если известно. */
    @Nullable
    public DamageSource source() {
        return source;
    }

    /** Мгновенная смерть (попадание в голову, огромный урон). */
    public boolean instant() {
        return instant;
    }
}
