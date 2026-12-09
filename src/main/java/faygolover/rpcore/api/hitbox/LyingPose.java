package faygolover.rpcore.api.hitbox;

/**
 * Положение лежащего на спине (или подвешенного) тела от мода тела:
 * {@code yaw} — разворот тела в градусах (как в DownedPose и BodyStubRenderer: ноги в сторону взгляда, голова назад),
 * {@code forwardShift} — сдвиг точки ступней вперёд по {@code yaw} (обычно 0,9 на земле, больше на каталке),
 * {@code lift} — подъём спины над землёй в блоках (~0,14),
 * {@code hanging} — тело висит вертикально (крюк).
 * @since 0.17.11
 */
public record LyingPose(float yaw, double forwardShift, double lift, boolean hanging) {
    public static LyingPose onGround(float yaw) {
        return new LyingPose(yaw, 0.9, 0.14, false);
    }
}
