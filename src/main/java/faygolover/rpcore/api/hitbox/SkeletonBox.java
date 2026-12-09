package faygolover.rpcore.api.hitbox;

/**
 * 11 анатомических коробок человекоподобного скелета (docs/20_hit_design.md §2).
 * Стыки коробок соответствуют шее, пояснице, плечам, локтям, бёдрам и коленям;
 * кисть и стопа выделяются по продольной координате нижней коробки конечности.
 * @since 0.17.11
 */
public enum SkeletonBox {
    HEAD(8.0, 8.0, 8.0, 1.00, "head", null, 0.0),
    CHEST(8.0, 7.0, 4.0, 1.00, "chest", null, 0.0),
    ABDOMEN(8.0, 5.0, 4.0, 1.00, "abdomen", null, 0.0),
    RIGHT_UPPER_ARM(4.0, 5.0, 4.0, 0.75, "right_upper_arm", null, 0.0),
    RIGHT_LOWER_ARM(4.0, 7.0, 4.0, 0.55, "right_forearm", "right_hand", 2.5 / 7.0),
    LEFT_UPPER_ARM(4.0, 5.0, 4.0, 0.75, "left_upper_arm", null, 0.0),
    LEFT_LOWER_ARM(4.0, 7.0, 4.0, 0.55, "left_forearm", "left_hand", 2.5 / 7.0),
    RIGHT_UPPER_LEG(4.0, 6.0, 4.0, 0.75, "right_thigh", null, 0.0),
    RIGHT_LOWER_LEG(4.0, 6.0, 4.0, 0.55, "right_shin", "right_foot", 2.5 / 6.0),
    LEFT_UPPER_LEG(4.0, 6.0, 4.0, 0.75, "left_thigh", null, 0.0),
    LEFT_LOWER_LEG(4.0, 6.0, 4.0, 0.55, "left_shin", "left_foot", 2.5 / 6.0);

    public static final SkeletonBox[] VALUES = values();
    public static final int COUNT = VALUES.length;
    public static final int ALL_MASK = (1 << COUNT) - 1;

    /** Ширина, высота (длина вдоль кости) и глубина в модельных пикселях. */
    public final double widthPx;
    public final double heightPx;
    public final double depthPx;
    /** Плотность тканей коробки для потери энергии в канале пули. */
    public final double density;
    /** Основной id зоны тела (совпадает с id частей тела RP Medicine). */
    public final String primaryZone;
    /** Дистальная зона на нижнем конце коробки (кисть или стопа), либо null. */
    public final String distalZone;
    /** Доля длины снизу коробки (0..1), которую занимает {@link #distalZone}. */
    public final double distalShare;

    SkeletonBox(double widthPx, double heightPx, double depthPx, double density,
                String primaryZone, String distalZone, double distalShare) {
        this.widthPx = widthPx;
        this.heightPx = heightPx;
        this.depthPx = depthPx;
        this.density = density;
        this.primaryZone = primaryZone;
        this.distalZone = distalZone;
        this.distalShare = distalShare;
    }

    public int bit() {
        return 1 << ordinal();
    }

    /**
     * Определяет строковый id одной из 15 зон тела по локальной высоте {@code localY} в пределах {@code [-1..+1]}
     * ({@code +1} — верхний/проксимальный край коробки, {@code -1} — нижний/дистальный край).
     */
    public String zoneId(double localY) {
        if (distalZone != null) {
            double fromBottom = (localY + 1.0) * 0.5;
            if (fromBottom < distalShare) return distalZone;
        }
        return primaryZone;
    }

    /** Нижняя полоса коробки головы (1,5 пикселя из 8) — область шеи. */
    public boolean isNeck(double localY) {
        if (this != HEAD) return false;
        double fromBottom = (localY + 1.0) * 0.5;
        return fromBottom < (1.5 / 8.0);
    }
}
