package faygolover.rpcore.api;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Сущность-тело, которое мод тела может волочь, как своё тело вышедшего игрока (RP Boss — труп). Реализует сама
 * сущность. Сервер.
 * @since 0.17.0
 */
public interface DraggableBody {
    /** Можно ли сейчас тащить (труп ведущего может быть закреплён). */
    default boolean canDrag(Player by) {
        return true;
    }

    /** Поставить тело в точку волока (на земле под ней) с поворотом. */
    void dragTo(Vec3 pos, float yaw);
}
