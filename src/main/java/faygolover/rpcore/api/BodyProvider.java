package faygolover.rpcore.api;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * Мод, который ведёт тело игрока (сейчас — RP Medicine). Когда он стоит, другие моды семейства не убирают свои
 * механики, а переводят их на него: перк «Живучий» — через черту, «Бешенство ботаника» — от состояния тела,
 * «Неудачливый» подворачивает ногу настоящей травмой, кофеиновая ломка — физиологией веществ.
 * Регистрирует — {@link RpCoreAPI#registerBody}. Методы вызываются на сервере.
 * <p>
 * Новые вызовы — с ответом «не умею» по умолчанию (false, 1, true): вызывающий мод тогда обходится простой версией.
 * Что мод тела ведёт на самом деле — {@link #handles} ({@link RpIds#BODY_BRUISES}, {@link RpIds#BODY_MUSCLES}…).
 */
public interface BodyProvider {
    /** Ведёт ли мод эту часть физиологии ({@link RpIds#BODY_HEALTH}, {@link RpIds#BODY_CAFFEINE}…). */
    boolean handles(ResourceLocation feature);

    /** Общее состояние, 0–1 (1 — здоров). Вместо ванильной доли здоровья. */
    float condition(Player player);

    /**
     * Человек без сознания (нокдаун и т. п.): не говорит, не пользуется КПК. По умолчанию — в сознании.
     * @since 0.3.3
     */
    default boolean unconscious(Player player) {
        return false;
    }

    /** Неудачное падение: подвернуть ногу настоящей травмой. true — сделано. */
    default boolean sprain(Player player) {
        return false;
    }

    /** Обморок (голодный, от жажды) на {@code seconds} секунд. true — сделано; иначе вызывающий обходится сам. */
    default boolean faint(Player player, int seconds) {
        return false;
    }

    /** Вес тела, кг, или NaN — мод тела его не ведёт (первое знакомство мода питания с игроком). */
    default double weightKg(Player player) {
        return Double.NaN;
    }

    /** Доля жира, %, или NaN. */
    default double bodyFatPercent(Player player) {
        return Double.NaN;
    }

    /**
     * Ушиб части тела ({@link RpIds#PARTS}): уронил гантель на ногу, упал с турника, груша по голове.
     * {@code severity} 0–1 (1 — сильный ушиб). true — сделано.
     * @since 0.5.0
     */
    default boolean bruise(Player player, ResourceLocation part, double severity) {
        return false;
    }

    /**
     * Перегрузка мышц части тела: 1 — боль в мышцах, 2 — растяжение, 3 — надрыв. true — сделано.
     * @since 0.5.0
     */
    default boolean strain(Player player, ResourceLocation part, int stage) {
        return false;
    }

    /**
     * Можно ли сейчас нагружать часть тела (тренировка): нельзя при переломе, вывихе, сильной боли, без конечности.
     * @since 0.5.0
     */
    default boolean canExert(Player player, ResourceLocation part) {
        return true;
    }

    /**
     * Насколько хорошо человек сейчас учится, 0–1 (боль, обморок): множитель опыта всех навыков.
     * @since 0.5.0
     */
    default double learningFactor(Player player) {
        return 1.0;
    }

    /**
     * Последствие питания и прочих долгих состояний ({@link RpIds#COND_OVERFILL}, {@link RpIds#COND_SCURVY}…).
     * {@code severity} 0–1; 0 — состояние прошло. Вызывающий шлёт его заново, пока оно длится (не чаще раза в
     * секунду), мод тела сам решает, что человек чувствует и что видно при осмотре. true — мод это ведёт.
     * @since 0.5.0
     */
    default boolean condition(Player player, ResourceLocation id, double severity) {
        return false;
    }

    /**
     * Показать игроку ощущение (ключ перевода, например {@code rpculinary.sense.heavy}) так же, как свои — текстом
     * над панелью. true — показано; иначе вызывающий показывает сам.
     * @since 0.5.0
     */
    default boolean sensation(Player player, String key) {
        return false;
    }

    /**
     * Снотворное в крови: 0 — нет; больше 0 — действует (сила, 1 — одна доза). RP Needs: уснуть можно при любой
     * бодрости, сон крепкий. @since 0.11.0
     */
    default double sleepAid(Player player) {
        return 0;
    }

    /** Лежит на больничной койке (RP Medicine): для сна — как кровать, засыпать через {@code /sleep}. @since 0.11.0 */
    default boolean inHospitalBed(Player player) {
        return false;
    }

    /** Боль 0–100 (что чувствует, с обезболиванием) и седация 0–100 (сила успокоительного). @since 0.11.0 */
    default double pain(Player player) {
        return 0;
    }

    default double sedation(Player player) {
        return 0;
    }

    /** Руки работают: не связан, не зафиксирован, не лежит, есть хотя бы одна рабочая. @since 0.14.0 */
    default boolean handsFree(Player player) {
        return true;
    }

    /** Опьянение 0–100. @since 0.14.0 */
    default double intoxication(Player player) {
        return 0;
    }

    /** Действует стимулятор: уснуть нельзя, как при кофеине. @since 0.14.0 */
    default boolean stimulated(Player player) {
        return false;
    }

    /** Температура среды за пределами нормы (минус — холод, 0 — норма или не ведётся). @since 0.14.0 */
    default double temperatureOffset(Player player) {
        return 0;
    }

    /** Чьё это тело вышедшего игрока, или null — это не тело. @since 0.14.0 */
    @org.jetbrains.annotations.Nullable
    default java.util.UUID bodyOwner(net.minecraft.world.entity.Entity entity) {
        return null;
    }

    /**
     * Насколько сущность «лежит». Отвечает и за игрока, и за тело вышедшего игрока (оно лежит как мёртвое —
     * {@link DownState#CLINICAL}). По умолчанию — на ногах. @since 0.15.0
     */
    default DownState down(net.minecraft.world.entity.Entity entity) {
        return DownState.NONE;
    }

    /** Состояние «лежит»: порядок — по тяжести. @since 0.15.0 */
    enum DownState {
        /** На ногах. */
        NONE,
        /** Обморок. */
        FAINT,
        /** Нокдаун. */
        KNOCKDOWN,
        /** Клиническая смерть (и тело вышедшего игрока). */
        CLINICAL
    }

    /** Идёт ломка по любому веществу. @since 0.15.0 */
    default boolean withdrawal(Player player) {
        return false;
    }

    /** Зависим, ломки сейчас нет, но тянет (скоро начнётся или острая фаза прошла). @since 0.15.0 */
    default boolean craving(Player player) {
        return false;
    }

    /** Id вещества, к которому бывшего зависимого тянет под стрессом, или null. @since 0.15.0 */
    @org.jetbrains.annotations.Nullable
    default String formerAddiction(Player player) {
        return null;
    }

    /** Сила антипсихотика в крови (0 — нет). @since 0.15.0 */
    default double antipsychotic(Player player) {
        return 0;
    }

    /**
     * Заражение крови (испорченная еда, грязная вода): сепсис не ниже {@code sepsis} (0–100) и его рост ещё
     * {@code hours} часов. true — мод тела это ведёт; иначе вызывающий обходится простой версией. @since 0.15.0
     */
    default boolean infect(Player player, double sepsis, double hours) {
        return false;
    }

    /**
     * Снимок медсостояния игрока (раны, кровь, лекарства, лежит ли) для возврата позже (RP Boss). null — не умею.
     * @since 0.17.0
     */
    @org.jetbrains.annotations.Nullable
    default net.minecraft.nbt.CompoundTag snapshot(net.minecraft.server.level.ServerPlayer player) {
        return null;
    }

    /**
     * Вернуть снимок {@link #snapshot}: сначала снять текущее (нокдаун, клиническая смерть), потом загрузить и отправить
     * клиенту. false — не умею (снимок чужого формата, другой мод тела). @since 0.17.0
     */
    default boolean restore(net.minecraft.server.level.ServerPlayer player, net.minecraft.nbt.CompoundTag snapshot) {
        return false;
    }

    /**
     * Насколько медленнее растёт стресс от того, что в крови (боевые стимуляторы Medicine): 0 — как обычно, 1 — не растёт.
     * Читает мод психики. @since 0.17.0
     */
    default double stressResist(Player player) {
        return 0;
    }

    /**
     * Вспышка боли без раны: {@code pain} 0–100 (60 — сильная), спадает за {@code seconds}. Для того, что болит, но
     * следов на теле не оставляет (фантомные руки RP Paranormal). true — мод тела это ведёт. @since 0.17.4
     */
    default boolean painSpike(Player player, double pain, double seconds) {
        return false;
    }

    /**
     * Доля потерянной крови 0…1 ({@code 1 − объём / норма}); NaN — крови мод тела не ведёт. Сервер. @since 0.17.7
     */
    default double bloodLoss(Player player) {
        return Double.NaN;
    }

    /**
     * Списать {@code ml} мл крови из сосудов (как кровопотеря: бледность, восстановление как всегда). true —
     * списано. Сервер. @since 0.17.7
     */
    default boolean drawBlood(Player player, double ml) {
        return false;
    }

    /** Вернуть {@code ml} мл крови, не больше нормы. true — мод тела это ведёт. Сервер. @since 0.17.7 */
    default boolean returnBlood(Player player, double ml) {
        return false;
    }

    /**
     * Остановить внешнее кровотечение на {@code seconds} секунд: раны не заживают, внутреннее не трогается. true —
     * мод тела это ведёт. Сервер. @since 0.17.7
     */
    default boolean stanchBleeding(Player player, int seconds) {
        return false;
    }

    /**
     * Снимок тела в момент смерти для трупа ({@link ExaminableBody}): раны, органы, причина и время смерти. Сам игрок
     * не меняется. {@code source} — что убило, если известно. null — не умею. Сервер. @since 0.17.9
     */
    @org.jetbrains.annotations.Nullable
    default net.minecraft.nbt.CompoundTag corpseSnapshot(net.minecraft.server.level.ServerPlayer player,
                                                         @org.jetbrains.annotations.Nullable net.minecraft.world.damagesource.DamageSource source) {
        return null;
    }

    /**
     * Строить ли для этой сущности 11-боксовый анатомический скелет ({@link faygolover.rpcore.api.hitbox.RpHitboxes}).
     * По умолчанию — для всех игроков; мод тела включает его также для тел вышедших игроков, трупов и человекоподобных NPC.
     * Ответ для сущности не должен меняться: историю поз не-игроков Core заводит при их появлении в мире.
     * @since 0.17.11
     */
    default boolean skeletonHandles(net.minecraft.world.entity.LivingEntity entity) {
        return entity instanceof Player;
    }

    /**
     * Битовая маска присутствующих коробок скелета ({@link faygolover.rpcore.api.hitbox.SkeletonBox#bit()}).
     * Отнятая конечность без протеза выключается из маски и пропускает пули. @since 0.17.11
     */
    default int skeletonActiveBoxes(net.minecraft.world.entity.LivingEntity entity) {
        return faygolover.rpcore.api.hitbox.SkeletonBox.ALL_MASK;
    }

    /**
     * Если сущность лежит на спине (нокдаун, обморок, койка, каталка, тело вышедшего игрока, труп) или подвешена,
     * возвращает её серверный разворот и смещение; иначе {@code null}. @since 0.17.11
     */
    @org.jetbrains.annotations.Nullable
    default faygolover.rpcore.api.hitbox.LyingPose skeletonLyingPose(net.minecraft.world.entity.LivingEntity entity) {
        return null;
    }

    /**
     * Хват оружия для серверной позы рук: 0 — обычно, 1 — держит оружие двумя руками, 2 — прицеливается. @since 0.17.11
     */
    default int skeletonWeaponStance(net.minecraft.world.entity.LivingEntity entity) {
        return 0;
    }
}
