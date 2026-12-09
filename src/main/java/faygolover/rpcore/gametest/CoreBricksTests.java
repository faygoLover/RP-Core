package faygolover.rpcore.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonPrimitive;
import faygolover.rpcore.RpCore;
import faygolover.rpcore.api.BodyNorms;
import faygolover.rpcore.api.BodyProfile;
import faygolover.rpcore.api.BodyProvider;
import faygolover.rpcore.api.MindProvider;
import faygolover.rpcore.api.RpCoreAPI;
import faygolover.rpcore.api.TraitProvider;
import faygolover.rpcore.api.Worn;
import faygolover.rpcore.api.data.Matcher;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * Малые общие механизмы RP Core 0.15–0.16: надетое ({@link Worn}) без Curios, эталон времени тела, {@link Matcher},
 * розетки с ответами по умолчанию (тело, психика, знания, свет, уровни навыков, питание), выдача достижения по id,
 * гистерезис состояния тела.
 */
@GameTestHolder(RpCore.MODID)
@PrefixGameTestTemplate(false)
public final class CoreBricksTests {
    private CoreBricksTests() {}

    static final String T = "platform";

    /** Без Curios (тесты Core идут без него) все методы отвечают «ничего не надето» и не падают. */
    @GameTest(template = T, batch = "core_bricks_1")
    public static void wornWithoutCurios(GameTestHelper h) {
        ServerPlayer p = PlayerStoreTests.player(h);
        try {
            if (Worn.loaded()) { h.fail("Тест рассчитан на запуск без Curios"); return; }
            if (Worn.any(p, s -> true) || Worn.anyIn(p, List.of("head"), s -> true)) h.fail("Без Curios что-то «надето»");
            if (!Worn.all(p, s -> true).isEmpty() || !Worn.all(p, s -> true, "pda").isEmpty()) h.fail("Без Curios список надетого не пуст");
            if (!Worn.first(p, "head").isEmpty() || !Worn.inSlot(p, "head").isEmpty()) h.fail("Без Curios в слоте что-то есть");
            if (!Worn.find(p, s -> true).isEmpty()) h.fail("Без Curios find что-то нашёл");
            Worn.touched(p, "head");
        } finally {
            PlayerStoreTests.remove(h, p);
        }
        h.succeed();
    }

    /** Эталон времени тела: скорость — это ход времени тела, делённый на эталон. */
    @GameTest(template = T, batch = "core_bricks_2")
    public static void bodyRate(GameTestHelper h) {
        if (RpCoreAPI.BODY_REFERENCE != 8.0) h.fail("Эталон времени тела изменился: под 8 подобраны числа механик");
        if (RpCoreAPI.bodyRate() != RpCoreAPI.bodyScale() / 8.0) h.fail("bodyRate не равен bodyScale / эталон");
        h.succeed();
    }

    /** Matcher: id, тег, одна строка, массив, пусто, мусор. */
    @GameTest(template = T, batch = "core_bricks_3")
    public static void matcher(GameTestHelper h) {
        var stone = Items.STONE.builtInRegistryHolder();
        var planks = Items.OAK_PLANKS.builtInRegistryHolder();
        Matcher<Item> byId = Matcher.parse(new JsonPrimitive("minecraft:stone"), Registries.ITEM);
        if (byId.isEmpty() || !byId.matches(stone) || byId.matches(planks)) h.fail("Одна строка с id разобрана не так");
        Matcher<Item> byTag = Matcher.parse(new JsonPrimitive("#minecraft:planks"), Registries.ITEM);
        if (!byTag.matches(planks) || byTag.matches(stone)) h.fail("Тег разобран не так");
        JsonArray arr = new JsonArray();
        arr.add(" minecraft:stone ");
        arr.add("#minecraft:planks");
        arr.add("Это Не Id");
        Matcher<Item> both = Matcher.parse(arr, Registries.ITEM);
        if (!both.matches(stone) || !both.matches(planks) || both.matches(Items.DIRT.builtInRegistryHolder()))
            h.fail("Массив из id и тега разобран не так");
        Matcher<Item> none = Matcher.parse(null, Registries.ITEM);
        if (!none.isEmpty() || none.matches(stone)) h.fail("Пустой список должен быть пустым и ни с чем не совпадать");
        Matcher<Item> junk = Matcher.of(List.of("Это Не Id"), Registries.ITEM);
        if (!junk.isEmpty()) h.fail("Мусорная строка попала в список");
        if (!Matcher.of(List.of("minecraft:dirt"), Registries.ITEM).matches(Items.DIRT.builtInRegistryHolder())) h.fail("Matcher.of не работает");
        h.succeed();
    }

    /** Новые вызовы тела и черт отвечают «не умею», пока мод их не реализовал: старые поставщики не ломаются. */
    @GameTest(template = T, batch = "core_bricks_4")
    public static void providerDefaults(GameTestHelper h) {
        ServerPlayer p = PlayerStoreTests.player(h);
        try {
            BodyProvider body = new BodyProvider() {
                @Override
                public boolean handles(ResourceLocation feature) {
                    return false;
                }

                @Override
                public float condition(Player player) {
                    return 1;
                }
            };
            if (body.down(p) != BodyProvider.DownState.NONE || body.withdrawal(p) || body.craving(p) || body.formerAddiction(p) != null
                    || body.antipsychotic(p) != 0 || body.infect(p, 50, 2)) h.fail("Новые вызовы тела по умолчанию отвечают не «не умею»");
            if (BodyProvider.DownState.CLINICAL.ordinal() != 3 || BodyProvider.DownState.FAINT.ordinal() != 1)
                h.fail("Порядок DownState изменился: на него опирается перевод с числового уровня");
            ResourceLocation know = new ResourceLocation(RpCore.MODID, "test_knowledge");
            if (new TraitProvider() {}.teach(p, know) != -1) h.fail("teach по умолчанию не −1");
            if (RpCoreAPI.grantKnowledge(p, know) != -1) h.fail("Без мода черт знание «выдано»");
            int[] calls = {0};
            RpCoreAPI.registerProvider(new TraitProvider() {
                @Override
                public int teach(ServerPlayer player, ResourceLocation trait) {
                    if (!trait.equals(know)) return -1;
                    return calls[0]++ == 0 ? 1 : 0;
                }
            });
            if (RpCoreAPI.grantKnowledge(p, know) != 1 || RpCoreAPI.grantKnowledge(p, know) != 0) h.fail("Ответ мода черт не дошёл");
            if (RpCoreAPI.grantKnowledge(p, new ResourceLocation(RpCore.MODID, "other")) != -1) h.fail("Чужое знание «выдано»");

            // 0.16.0: дробный и наработанный уровень. Старый поставщик (только skill) — оба равны skill.
            ResourceLocation oldSkill = new ResourceLocation(RpCore.MODID, "test_skill_old");
            ResourceLocation newSkill = new ResourceLocation(RpCore.MODID, "test_skill_new");
            RpCoreAPI.registerProvider(new TraitProvider() {
                @Override
                public boolean managesSkill(ResourceLocation s) {
                    return s.equals(oldSkill);
                }

                @Override
                public int skill(Player player, ResourceLocation s) {
                    return 7;
                }
            });
            RpCoreAPI.registerProvider(new TraitProvider() {
                @Override
                public boolean managesSkill(ResourceLocation s) {
                    return s.equals(newSkill);
                }

                @Override
                public int skill(Player player, ResourceLocation s) {
                    return 5;
                }

                @Override
                public double skillValue(Player player, ResourceLocation s) {
                    return 4.6;
                }

                @Override
                public int skillBase(Player player, ResourceLocation s) {
                    return 8;
                }
            });
            if (RpCoreAPI.skillValue(p, oldSkill).orElse(-1) != 7 || RpCoreAPI.skillBase(p, oldSkill).orElse(-1) != 7)
                h.fail("Старый поставщик: skillValue и skillBase не равны skill");
            if (Math.abs(RpCoreAPI.skillValue(p, newSkill).orElse(-1) - 4.6) > 1e-9 || RpCoreAPI.skillBase(p, newSkill).orElse(-1) != 8
                    || RpCoreAPI.skill(p, newSkill).orElse(-1) != 5) h.fail("Ответ поставщика о дробном и наработанном уровне не дошёл");
            ResourceLocation none = new ResourceLocation(RpCore.MODID, "test_skill_none");
            if (RpCoreAPI.skillValue(p, none).isPresent() || RpCoreAPI.skillBase(p, none).isPresent()) h.fail("Никем не ведомый навык «есть»");

            // 0.16.0: питание. В тестах Core мода питания нет — баланс 0, мышцы целы.
            if (RpCoreAPI.nutrition() == null && (RpCoreAPI.energyBalance(p) != 0 || RpCoreAPI.muscleRealization(p) != 1))
                h.fail("Без мода питания баланс не 0 или мышцы не 1");
        } finally {
            PlayerStoreTests.remove(h, p);
        }
        h.succeed();
    }

    /** Состояние тела с гистерезисом: граница переходится только с запасом, в обе стороны; без прошлого — как раньше. */
    @GameTest(template = T, batch = "core_bricks_8")
    public static void bodyHysteresis(GameTestHelper h) {
        BodyProfile man = new BodyProfile(BodyProfile.Sex.MALE, 25, 175, true);   // жир: 8 / 20 / 25
        double w = 70;                                                            // ИМТ 22,9
        BodyNorms.BodyState N = BodyNorms.BodyState.NORMAL, O = BodyNorms.BodyState.OVER, U = BodyNorms.BodyState.UNDER;
        if (BodyNorms.state(man, w, 20.5, null, 1, 0.3) != O) h.fail("Без прошлого состояния гистерезис не должен действовать");
        if (BodyNorms.state(man, w, 20.5, N, 1, 0.3) != N) h.fail("Норма → выше нормы раньше запаса (20,5 % при границе 20 и запасе 1)");
        if (BodyNorms.state(man, w, 21.0, N, 1, 0.3) != O) h.fail("Норма → выше нормы не сработала на 21 %");
        if (BodyNorms.state(man, w, 19.5, O, 1, 0.3) != O) h.fail("Выше нормы → норма раньше запаса (19,5 %)");
        if (BodyNorms.state(man, w, 18.9, O, 1, 0.3) != N) h.fail("Выше нормы → норма не сработала на 18,9 %");
        if (BodyNorms.state(man, w, 30, N, 1, 0.3) != BodyNorms.BodyState.OBESE) h.fail("Скачок через две границы не дошёл до ожирения");
        if (BodyNorms.state(man, w, 7.5, N, 1, 0.3) != N) h.fail("Норма → ниже нормы раньше запаса (7,5 % при границе 8)");
        if (BodyNorms.state(man, w, 6.9, N, 1, 0.3) != U) h.fail("Норма → ниже нормы не сработала на 6,9 %");
        double h2 = 1.75 * 1.75;
        if (BodyNorms.state(man, 17.6 * h2, 15, U, 1, 0.3) != U) h.fail("ИМТ 17,6: ниже нормы → норма раньше запаса 0,3");
        if (BodyNorms.state(man, 17.9 * h2, 15, U, 1, 0.3) != N) h.fail("ИМТ 17,9: ниже нормы → норма не сработала");
        if (BodyNorms.state(man, w, 20.5, N, 0, 0) != O) h.fail("Нулевой запас — не как без гистерезиса");
        if (BodyNorms.state(man, Double.NaN, 20, O, 1, 0.3) != N) h.fail("Вес неизвестен — не норма");
        h.succeed();
    }

    /** Психика и свет: без поставщика — «нет», с поставщиком — вызов доходит; ноль и минус не передаются. */
    @GameTest(template = T, batch = "core_bricks_5")
    public static void mindAndLight(GameTestHelper h) {
        ServerPlayer p = PlayerStoreTests.player(h);
        try {
            if (RpCoreAPI.stressImpulse(p, 5) || RpCoreAPI.sanityHit(p, 5)) h.fail("Без мода психики вызов «принят»");
            double[] got = {0, 0};
            RpCoreAPI.registerMind(new MindProvider() {
                @Override
                public void stressImpulse(ServerPlayer player, double amount) {
                    got[0] += amount;
                }

                @Override
                public void sanityHit(ServerPlayer player, double amount) {
                    got[1] += amount;
                }
            });
            if (!RpCoreAPI.stressImpulse(p, 5) || !RpCoreAPI.sanityHit(p, 2)) h.fail("С модом психики вызов не принят");
            RpCoreAPI.stressImpulse(p, 0);
            RpCoreAPI.sanityHit(p, -3);
            if (got[0] != 5 || got[1] != 2) h.fail("До мода психики дошло не то: " + got[0] + ", " + got[1]);
            RpCoreAPI.registerMind(null);

            if (RpCoreAPI.carriesLight(p)) h.fail("Без поставщиков игрок «несёт свет»");
            ResourceLocation a = new ResourceLocation(RpCore.MODID, "test_light_a"), b = new ResourceLocation(RpCore.MODID, "test_light_b");
            RpCoreAPI.registerLight(a, e -> false);
            RpCoreAPI.registerLight(b, e -> e == p);
            if (!RpCoreAPI.carriesLight(p)) h.fail("Один поставщик сказал «да», а общий ответ — «нет»");
            RpCoreAPI.registerLight(b, e -> false);
            if (RpCoreAPI.carriesLight(p)) h.fail("Повторная регистрация под тем же id не заменила поставщика");
        } finally {
            PlayerStoreTests.remove(h, p);
        }
        h.succeed();
    }

    /** Достижение по id: ванильное выдаётся целиком, повтор — тоже «да», несуществующее — «нет». */
    @GameTest(template = T, batch = "core_bricks_6")
    public static void grantAdvancement(GameTestHelper h) {
        ServerPlayer p = PlayerStoreTests.player(h);
        try {
            ResourceLocation id = new ResourceLocation("minecraft", "story/mine_stone");
            var adv = p.server.getAdvancements().getAdvancement(id);
            if (adv == null) { h.fail("В тестовом мире нет ванильного достижения " + id); return; }
            if (p.getAdvancements().getOrStartProgress(adv).isDone()) h.fail("Достижение есть у нового игрока до выдачи");
            if (!RpCoreAPI.grantAdvancement(p, id)) h.fail("Существующее достижение не выдано");
            if (!p.getAdvancements().getOrStartProgress(adv).isDone()) h.fail("После выдачи достижение не получено");
            if (!RpCoreAPI.grantAdvancement(p, id)) h.fail("Повторная выдача ответила «нет»");
            if (RpCoreAPI.grantAdvancement(p, new ResourceLocation(RpCore.MODID, "no_such_advancement"))) h.fail("Несуществующее достижение «выдано»");
        } finally {
            PlayerStoreTests.remove(h, p);
        }
        h.succeed();
    }

    /** Отчёт совместимости: строка мода видна, повтор заменяет прежнюю, короткая форма смотрит на список модов. */
    @GameTest(template = T, batch = "core_bricks_7")
    public static void compatReport(GameTestHelper h) {
        RpCoreAPI.reportCompat("rpcore_test", "some_mod", RpCoreAPI.CompatState.BROKEN, "нет класса");
        RpCoreAPI.reportCompat("rpcore_test", "some_mod", RpCoreAPI.CompatState.ON, "");
        long mine = RpCoreAPI.compat().stream().filter(i -> i.modId().equals("rpcore_test")).count();
        if (mine != 1) h.fail("Повторное сообщение не заменило прежнее: строк " + mine);
        if (RpCoreAPI.compat().stream().noneMatch(i -> i.modId().equals("rpcore_test") && i.state() == RpCoreAPI.CompatState.ON))
            h.fail("В отчёте не то состояние");
        if (RpCoreAPI.reportCompat("rpcore_test", "no_such_mod_installed")) h.fail("Несуществующий мод «стоит»");
        if (!RpCoreAPI.reportCompat("rpcore_test", "rpcore")) h.fail("RP Core «не стоит»");
        if (RpCoreAPI.compat().stream().noneMatch(i -> i.modId().equals(RpCore.MODID) && i.integration().equals("curios")
                && i.state() == RpCoreAPI.CompatState.ABSENT)) h.fail("RP Core не сообщил о своей интеграции с Curios");
        h.succeed();
    }

    /** Правила тела (0.17.0): без поставщиков — ничего не запрещено и живучесть 1; несколько — ИЛИ и произведение. Пятна без поставщика — «нет». */
    @GameTest(template = T, batch = "core_bricks_9")
    public static void bodyRulesAndStains(GameTestHelper h) {
        ServerPlayer p = PlayerStoreTests.player(h);
        ResourceLocation a = new ResourceLocation(RpCore.MODID, "test_rules_a"), b = new ResourceLocation(RpCore.MODID, "test_rules_b");
        try {
            if (RpCoreAPI.bodyForbids(p, "fracture") || RpCoreAPI.bodyToughness(p) != 1.0) h.fail("Без поставщиков правила есть");
            RpCoreAPI.registerBodyRules(a, new faygolover.rpcore.api.BodyRulesProvider() {
                @Override
                public double toughness(Player player) {
                    return 2.0;
                }
            });
            RpCoreAPI.registerBodyRules(b, new faygolover.rpcore.api.BodyRulesProvider() {
                @Override
                public boolean forbids(Player player, String rule) {
                    return player == p && rule.equals("fracture");
                }

                @Override
                public double toughness(Player player) {
                    return 1.5;
                }
            });
            if (!RpCoreAPI.bodyForbids(p, "fracture") || RpCoreAPI.bodyForbids(p, "burn")) h.fail("Запрет дошёл не так");
            if (Math.abs(RpCoreAPI.bodyToughness(p) - 3.0) > 1e-9) h.fail("Живучесть не произведение: " + RpCoreAPI.bodyToughness(p));
            if (!faygolover.rpcore.api.RpIds.BODY_RULES.contains("headshot_death")) h.fail("Нет id правила");
            if (!RpCoreAPI.stainsAvailable() && RpCoreAPI.stain(p.serverLevel(), 0, 0, 0, "blood", 1, 1)) h.fail("Пятно без поставщика");
        } finally {
            RpCoreAPI.registerBodyRules(a, null);
            RpCoreAPI.registerBodyRules(b, null);
            PlayerStoreTests.remove(h, p);
        }
        h.succeed();
    }

    /** Анатомический скелет 11 коробок (0.17.11): голова, грудь, кисть, стопа, промах мимо угла AABB, маска ампутации и лежачая поза. */
    @GameTest(template = T, batch = "core_bricks_10")
    public static void skeletonHitboxes(GameTestHelper h) {
        ServerPlayer p = PlayerStoreTests.player(h);
        try {
            p.setPos(10.0, 64.0, 10.0);
            p.yBodyRot = 0f;
            p.setYHeadRot(0f);
            p.setXRot(0f);
            var sk = faygolover.rpcore.api.hitbox.RpHitboxes.current(p);

            // Выстрел спереди (+Z -> -Z при yaw=0 игрок смотрит в +Z) в центр головы (y = 64 + 1,64)
            var headHit = sk.traceFirst(new net.minecraft.world.phys.Vec3(10.0, 65.64, 13.0),
                    new net.minecraft.world.phys.Vec3(10.0, 65.64, 7.0), 0.0);
            if (headHit == null || !headHit.zoneId().equals("head")) h.fail("Выстрел в голову не попал в head: " + headHit);

            // Выстрел спереди в грудь (y = 64 + 1,20) — грань FRONT, угол ~0° (cos ~ 1)
            var chestHit = sk.traceFirst(new net.minecraft.world.phys.Vec3(10.0, 65.20, 13.0),
                    new net.minecraft.world.phys.Vec3(10.0, 65.20, 7.0), 0.0);
            if (chestHit == null || !chestHit.zoneId().equals("chest")
                    || chestHit.face() != faygolover.rpcore.api.hitbox.Obb.Face.FRONT
                    || chestHit.cosIncidence() < 0.99)
                h.fail("Выстрел в грудь дал неверный результат: " + chestHit);

            // Выстрел в правую кисть (при yaw=0 правая сторона тела по -X: x = 10 - 0,35, низ руки y = 64 + 0,76)
            var handHit = sk.traceFirst(new net.minecraft.world.phys.Vec3(9.65, 64.76, 13.0),
                    new net.minecraft.world.phys.Vec3(9.65, 64.76, 7.0), 0.0);
            if (handHit == null || !handHit.zoneId().equals("right_hand")) h.fail("Выстрел в правую кисть: " + handHit);

            // Выстрел в правую стопу (x = 10 - 0,12, y = 64 + 0,08)
            var footHit = sk.traceFirst(new net.minecraft.world.phys.Vec3(9.88, 64.08, 13.0),
                    new net.minecraft.world.phys.Vec3(9.88, 64.08, 7.0), 0.0);
            if (footHit == null || !footHit.zoneId().equals("right_foot")) h.fail("Выстрел в правую стопу: " + footHit);

            // Выстрел в пустой угол ванильного AABB рядом с головой (x = 10 - 0,29, y = 65,64) без запаса — промах!
            var missCorner = sk.traceFirst(new net.minecraft.world.phys.Vec3(9.71, 65.64, 13.0),
                    new net.minecraft.world.phys.Vec3(9.71, 65.64, 7.0), 0.0);
            if (missCorner != null) h.fail("Пустой угол AABB у головы засчитался попаданием: " + missCorner);

            // Отключение правой нижней руки маской ампутации — луч проходит мимо!
            int maskNoArm = faygolover.rpcore.api.hitbox.SkeletonBox.ALL_MASK
                    & ~faygolover.rpcore.api.hitbox.SkeletonBox.RIGHT_LOWER_ARM.bit();
            var amputated = new faygolover.rpcore.api.hitbox.BodySkeleton(
                    java.util.Arrays.stream(faygolover.rpcore.api.hitbox.SkeletonBox.VALUES).map(sk::box).toArray(faygolover.rpcore.api.hitbox.Obb[]::new),
                    maskNoArm, sk.poseKind());
            if (amputated.traceFirst(new net.minecraft.world.phys.Vec3(9.65, 64.76, 13.0),
                    new net.minecraft.world.phys.Vec3(9.65, 64.76, 7.0), 0.0) != null)
                h.fail("Отнятая рука без протеза поймала пулю");

            // Присед: голова игры на 4,2 пикселя ниже и не сдвинута вперёд, ноги на 4 пикселя сзади (0.17.12)
            p.setPose(net.minecraft.world.entity.Pose.CROUCHING);
            var crouch = faygolover.rpcore.api.hitbox.RpHitboxes.current(p);
            var head = crouch.box(faygolover.rpcore.api.hitbox.SkeletonBox.HEAD);
            var shin = crouch.box(faygolover.rpcore.api.hitbox.SkeletonBox.RIGHT_LOWER_LEG);
            if (crouch.poseKind() != faygolover.rpcore.api.hitbox.PoseKind.CROUCHING
                    || Math.abs(head.cy - (64 + 23.8 * 15 / 256 - 0.125)) > 0.01 || Math.abs(head.cz - 10.0) > 0.01
                    || Math.abs(shin.cz - (10.0 - 4 * 15 / 256.0)) > 0.01)
                h.fail("Присед не совпал с моделью: голова " + head.cy + "/" + head.cz + ", голень " + shin.cz);
        } finally {
            PlayerStoreTests.remove(h, p);
        }
        h.succeed();
    }
}
