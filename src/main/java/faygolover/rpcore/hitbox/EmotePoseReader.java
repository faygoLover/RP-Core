package faygolover.rpcore.hitbox;

import dev.kosmx.playerAnim.core.data.KeyframeAnimation;
import dev.kosmx.playerAnim.core.util.Pair;
import io.github.kosmx.emotes.api.events.server.ServerEmoteAPI;
import net.minecraftforge.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Чтение текущих углов и сгибов эмоции Emotecraft на сервере ({@code ServerEmoteAPI.getPlayedEmote}).
 * Внутренний класс {@link Impl} загружается, только если установлен мод {@code emotecraft}.
 */
public final class EmotePoseReader {
    private EmotePoseReader() {}

    /** Углы одной части в радианах (как в ModelPart) + сгиб сустава и смещение в модельных пикселях. */
    public record PartAngles(float x, float y, float z, float pitch, float yaw, float roll, float bend, float bendDir) {
        public static final PartAngles ZERO = new PartAngles(0, 0, 0, 0, 0, 0, 0, 0);
    }

    public record EmoteFrame(
            PartAngles body,
            PartAngles head,
            PartAngles rightArm,
            PartAngles leftArm,
            PartAngles rightLeg,
            PartAngles leftLeg
    ) {}

    private static Boolean loaded;

    public static boolean available() {
        if (loaded == null) loaded = ModList.get() != null && ModList.get().isLoaded("emotecraft");
        return loaded;
    }

    @Nullable
    public static EmoteFrame read(UUID playerUuid) {
        if (!available() || playerUuid == null) return null;
        try {
            return Impl.read(playerUuid);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static final class Impl {
        @Nullable
        static EmoteFrame read(UUID uuid) {
            Pair<KeyframeAnimation, Integer> pair = ServerEmoteAPI.getPlayedEmote(uuid);
            if (pair == null || pair.getLeft() == null || pair.getRight() == null) return null;
            KeyframeAnimation anim = pair.getLeft();
            int tick = pair.getRight();
            if (anim.isInfinite && tick >= anim.endTick && anim.endTick > anim.returnToTick) {
                int loop = anim.endTick - anim.returnToTick;
                if (loop > 0) tick = anim.returnToTick + ((tick - anim.returnToTick) % loop);
            }
            return new EmoteFrame(
                    part(anim, "body", tick),
                    part(anim, "head", tick),
                    part(anim, "rightArm", tick),
                    part(anim, "leftArm", tick),
                    part(anim, "rightLeg", tick),
                    part(anim, "leftLeg", tick)
            );
        }

        private static PartAngles part(KeyframeAnimation anim, String name, int tick) {
            KeyframeAnimation.StateCollection sc = anim.getPart(name);
            if (sc == null || !sc.isEnabled()) return PartAngles.ZERO;
            return new PartAngles(
                    eval(sc.x, tick),
                    eval(sc.y, tick),
                    eval(sc.z, tick),
                    eval(sc.pitch, tick),
                    eval(sc.yaw, tick),
                    eval(sc.roll, tick),
                    sc.isBendable ? eval(sc.bend, tick) : 0f,
                    sc.isBendable ? eval(sc.bendDirection, tick) : 0f
            );
        }

        private static float eval(@Nullable KeyframeAnimation.StateCollection.State st, int tick) {
            if (st == null || !st.isEnabled()) return st != null ? st.defaultValue : 0f;
            List<KeyframeAnimation.KeyFrame> frames = st.getKeyFrames();
            if (frames == null || frames.isEmpty()) return st.defaultValue;
            int idx = st.findAtTick(tick);
            if (idx < 0) {
                KeyframeAnimation.KeyFrame first = frames.get(0);
                if (first.tick <= 0) return first.value;
                float t = Math.max(0f, Math.min(1f, tick / (float) first.tick));
                float e = first.ease != null ? first.ease.invoke(t) : t;
                return st.defaultValue + (first.value - st.defaultValue) * e;
            }
            KeyframeAnimation.KeyFrame cur = frames.get(idx);
            if (idx + 1 >= frames.size()) return cur.value;
            KeyframeAnimation.KeyFrame next = frames.get(idx + 1);
            int span = next.tick - cur.tick;
            if (span <= 0) return next.value;
            float t = Math.max(0f, Math.min(1f, (tick - cur.tick) / (float) span));
            float e = next.ease != null ? next.ease.invoke(t) : t;
            return cur.value + (next.value - cur.value) * e;
        }
    }
}
