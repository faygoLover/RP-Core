package faygolover.rpcore.hitbox;

import dev.kosmx.playerAnim.api.TransformType;
import dev.kosmx.playerAnim.api.layered.KeyframeAnimationPlayer;
import dev.kosmx.playerAnim.core.data.KeyframeAnimation;
import dev.kosmx.playerAnim.core.util.Pair;
import dev.kosmx.playerAnim.core.util.Vec3f;
import io.github.kosmx.emotes.api.events.server.ServerEmoteAPI;
import net.minecraftforge.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Текущая поза эмоции Emotecraft на сервере ({@code ServerEmoteAPI.getPlayedEmote}), посчитанная тем же проигрывателем
 * player-animation-lib, что и на клиенте. Внутренний класс {@link Impl} загружается, только если установлен мод {@code emotecraft}.
 */
public final class EmotePoseReader {
    private EmotePoseReader() {}

    private static Boolean loaded;

    public static boolean available() {
        if (loaded == null) loaded = ModList.get() != null && ModList.get().isLoaded("emotecraft");
        return loaded;
    }

    /** Поза эмоции игрока поверх {@code base} (чего эмоция не задаёт, остаётся как стоя) или null, если эмоции нет. */
    @Nullable
    public static ModelPose read(UUID playerUuid, ModelPose base) {
        if (!available() || playerUuid == null) return null;
        try {
            return Impl.read(playerUuid, base);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** Поза анимации на тике {@code tick} (отдельно от Emotecraft — для проверок). */
    static ModelPose pose(KeyframeAnimation anim, int tick, ModelPose base) {
        return Impl.pose(anim, tick, base);
    }

    private static final class Impl {
        @Nullable
        static ModelPose read(UUID uuid, ModelPose base) {
            Pair<KeyframeAnimation, Integer> pair = ServerEmoteAPI.getPlayedEmote(uuid);
            if (pair == null || pair.getLeft() == null || pair.getRight() == null) return null;
            return pose(pair.getLeft(), pair.getRight(), base);
        }

        static ModelPose pose(KeyframeAnimation anim, int tick, ModelPose base) {
            KeyframeAnimationPlayer pl = new KeyframeAnimationPlayer(anim, tick);
            Vec3f pos = pl.get3DTransform("body", TransformType.POSITION, 0f, Vec3f.ZERO);
            Vec3f rot = pl.get3DTransform("body", TransformType.ROTATION, 0f, Vec3f.ZERO);
            Vec3f bend = pl.get3DTransform("body", TransformType.BEND, 0f, Vec3f.ZERO);
            ModelPose.Root root = new ModelPose.Root(pos.getX(), pos.getY(), pos.getZ(),
                    rot.getX(), rot.getY(), rot.getZ(), bend.getX(), bend.getY());
            return new ModelPose(root,
                    bone(pl, "head", base.head()), bone(pl, "torso", base.torso()),
                    bone(pl, "rightArm", base.rightArm()), bone(pl, "leftArm", base.leftArm()),
                    bone(pl, "rightLeg", base.rightLeg()), bone(pl, "leftLeg", base.leftLeg()));
        }

        private static ModelPose.Bone bone(KeyframeAnimationPlayer pl, String name, ModelPose.Bone b) {
            Vec3f pos = pl.get3DTransform(name, TransformType.POSITION, 0f, new Vec3f((float) b.x(), (float) b.y(), (float) b.z()));
            Vec3f rot = pl.get3DTransform(name, TransformType.ROTATION, 0f, new Vec3f((float) b.xRot(), (float) b.yRot(), (float) b.zRot()));
            Vec3f bend = pl.get3DTransform(name, TransformType.BEND, 0f, Vec3f.ZERO);
            return new ModelPose.Bone(pos.getX(), pos.getY(), pos.getZ(), rot.getX(), rot.getY(), rot.getZ(), bend.getX(), bend.getY());
        }
    }
}
