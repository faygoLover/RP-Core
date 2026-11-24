package faygolover.rpcore.api.event;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.eventbus.api.Event;

/**
 * Медик осмотрел пациента (сервер). Шлёт мод тела (RP Medicine) после успешного осмотра; другие моды отдают
 * осмотревшему свои сведения о пациенте без прямой связи с модом тела (RP Culinary — карту пациента Диетологу).
 * Пациент — любое живое существо; кому нужен только игрок, проверяет сам.
 *
 * @since 0.16.0
 */
public class PatientExaminedEvent extends Event {
    private final ServerPlayer examiner;
    private final LivingEntity patient;

    public PatientExaminedEvent(ServerPlayer examiner, LivingEntity patient) {
        this.examiner = examiner;
        this.patient = patient;
    }

    public ServerPlayer examiner() {
        return examiner;
    }

    public LivingEntity patient() {
        return patient;
    }
}
