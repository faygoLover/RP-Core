package faygolover.rpcore;

import com.mojang.logging.LogUtils;
import faygolover.rpcore.api.RpCoreAPI;
import faygolover.rpcore.command.CoreCommand;
import faygolover.rpcore.command.TimeCommand;
import faygolover.rpcore.network.CoreNetwork;
import faygolover.rpcore.photo.PhotoServer;
import faygolover.rpcore.time.RpTime;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/**
 * RP Core — общая библиотека семейства RP-модов (RP Perks, RP Stamina, RP Medicine, RP Culinary, RP PDA). Каждый мод семейства
 * требует только её; друг с другом моды связываются через {@link RpCoreAPI}, поэтому работают и по
 * отдельности, и вместе.
 */
@Mod(RpCore.MODID)
public class RpCore {
    public static final String MODID = "rpcore";
    public static final Logger LOGGER = LogUtils.getLogger();

    public RpCore() {
        var modBus = FMLJavaModLoadingContext.get().getModEventBus();
        modBus.addListener(this::commonSetup);
        faygolover.rpcore.gm.GmRegistry.register(modBus);
        faygolover.rpcore.effect.RpEffects.register(modBus);
        net.minecraftforge.fml.ModLoadingContext.get().registerConfig(net.minecraftforge.fml.config.ModConfig.Type.COMMON, CoreConfig.SPEC);
        var bus = MinecraftForge.EVENT_BUS;
        // Данные игрока семейства: общий жизненный цикл (PlayerStore, PersistentTag).
        faygolover.rpcore.data.PlayerStores.init(modBus, bus);
        faygolover.rpcore.profile.BodyStates.register();
        registerTestData();
        bus.addListener(CoreCommand::register);
        bus.addListener(CoreCommand::logCompat);
        bus.addListener(TimeCommand::register);
        // Метки на предметах: /mark и строки в описании.
        bus.addListener(faygolover.rpcore.gm.ItemMarks::onCommands);
        bus.addListener(faygolover.rpcore.gm.ItemMarks::onTooltip);
        bus.addListener(faygolover.rpcore.command.PointCommand::register);
        bus.addListener(RpTime::onServerStarting);
        // Секунда неуязвимости игрока после пластины или портала.
        bus.addListener(faygolover.rpcore.gm.GmTeleport::onAttack);
        // Позы /sit, /lay и сон сидя или лёжа /sleep (0.11.0).
        bus.addListener(faygolover.rpcore.pose.Postures::register);
        bus.addListener(faygolover.rpcore.pose.Postures::onServerTick);
        bus.addListener(faygolover.rpcore.pose.Postures::onHurt);
        bus.addListener(faygolover.rpcore.pose.Postures::onLogout);
        bus.addListener(faygolover.rpcore.pose.Postures::onDimension);
        bus.addListener(faygolover.rpcore.pose.Postures::onRespawn);
        bus.addListener(faygolover.rpcore.pose.Postures::onSleepCount);
        bus.addListener(faygolover.rpcore.pose.Postures::onStartTracking);
        bus.addListener(faygolover.rpcore.pose.Postures::onSize);
        // Общая база напитков, еды и курева (вода, кофеин, алкоголь, никотин).
        bus.addListener((net.minecraftforge.event.AddReloadListenerEvent e) -> e.addListener(faygolover.rpcore.api.Consumables.LOADER));
        // «Съел или выпил долю»: без мода питания, который ведёт укусы и глотки, — целым предметом, когда доеден.
        bus.addListener((net.minecraftforge.event.entity.living.LivingEntityUseItemEvent.Finish e) -> {
            if (e.getEntity() instanceof net.minecraft.server.level.ServerPlayer sp
                    && !RpCoreAPI.nutritionHandles(faygolover.rpcore.api.RpIds.FOOD_PORTIONS))
                MinecraftForge.EVENT_BUS.post(new faygolover.rpcore.api.event.RpConsumeEvent(sp, e.getItem().copy(), 1));
        });
        // Фото игроков (медкарта, КПК).
        bus.addListener(PhotoServer::onLogin);
        bus.addListener(PhotoServer::onLogout);
        bus.addListener(PhotoServer::onServerStopped);
        bus.addListener(faygolover.rpcore.photo.PictureServer::onLogout);
        bus.addListener(faygolover.rpcore.photo.PictureServer::onServerStopped);
        // Анкета тела.
        bus.addListener(faygolover.rpcore.profile.ProfileServer::onLogin);
        bus.addListener(net.minecraftforge.eventbus.api.EventPriority.LOWEST, faygolover.rpcore.profile.CharacterWipe::onLogin);
        bus.addListener(faygolover.rpcore.profile.ProfileServer::onRespawn);
        bus.addListener(faygolover.rpcore.profile.ProfileServer::onDimension);
        // Замок семейства: доступ ведущего с выделенного сервера.
        bus.addListener(faygolover.rpcore.access.AccessServer::onLogin);
        bus.addListener(faygolover.rpcore.access.AccessServer::onLogout);
        bus.addListener(faygolover.rpcore.access.AccessServer::onServerTick);
        bus.addListener(faygolover.rpcore.access.AccessServer::onServerStopped);
        // Эффекты «Красные глаза» и «Помехи»: рассылка видящим, без частиц.
        bus.addListener(faygolover.rpcore.effect.EffectSync::onAdded);
        bus.addListener(faygolover.rpcore.effect.EffectSync::onRemove);
        bus.addListener(faygolover.rpcore.effect.EffectSync::onExpired);
        bus.addListener(faygolover.rpcore.effect.EffectSync::onJoin);
        bus.addListener(faygolover.rpcore.effect.EffectSync::onStartTracking);
        bus.addListener(faygolover.rpcore.effect.EffectSync::onServerTick);
        // Анатомический скелет 11 коробок: история поз за секунду под пинг стрелка (0.17.11).
        bus.addListener(faygolover.rpcore.hitbox.SkeletonHistory::onServerTick);
        bus.addListener(faygolover.rpcore.hitbox.SkeletonHistory::onJoin);
        bus.addListener(faygolover.rpcore.hitbox.SkeletonHistory::onLeave);
        bus.addListener(faygolover.rpcore.hitbox.SkeletonHistory::onLogout);
        bus.addListener(faygolover.rpcore.hitbox.SkeletonHistory::onServerStopped);
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> faygolover.rpcore.client.CoreClient.init(modBus));
    }

    /**
     * Тестовые хранилища для игровых тестов самого Core (запуск runGameTestServer этого мода). Класса в релизном
     * jar нет, поэтому по имени и только когда тесты Core включены.
     */
    private static void registerTestData() {
        if (!System.getProperty("forge.enabledGameTestNamespaces", "").contains(MODID)) return;
        try {
            Class.forName("faygolover.rpcore.gametest.CoreTestData").getMethod("register").invoke(null);
        } catch (ClassNotFoundException ignored) {
            // Релизная сборка: тестов в ней нет.
        } catch (ReflectiveOperationException ex) {
            LOGGER.error("RP Core: тестовые данные не зарегистрированы", ex);
        }
    }

    private void commonSetup(FMLCommonSetupEvent e) {
        CoreNetwork.register();
        // Свои необязательные интеграции — в общий отчёт (/rpcore compat).
        RpCoreAPI.reportCompat(MODID, "curios");
        RpCoreAPI.reportCompat(MODID, "emotecraft");
        RpCoreAPI.reportCompat(MODID, "jei");
        e.enqueueWork(() -> {
            faygolover.rpcore.effect.RpEffects.registerBrewing();
            RpCoreAPI.registerModule(MODID, "общая библиотека: навыки и черты, анкета тела, HUD, время RP, фото");
            RpCoreAPI.registerCommand(MODID, "/rpcore", "rpcore.help.rpcore", 0, false);
            RpCoreAPI.registerCommand(MODID, "/rpcore commands [мод]", "rpcore.help.commands", 0, false);
            RpCoreAPI.registerCommand(MODID, "/rpcore compat", "rpcore.help.compat", 2, false);
            RpCoreAPI.registerCommand(MODID, "/rpcore wipe <игрок> confirm", "rpcore.help.wipe", 2, false);
            RpCoreAPI.registerCommand(MODID, "/rpcore skill <игрок> <навык> [уровень|add <±уровни>]", "rpcore.help.skill", 2, false);
            RpCoreAPI.registerCommand(MODID, "/rpcore profile <игрок> [sex|age|height <значение>|reset]", "rpcore.help.profile", 2, false);
            RpCoreAPI.registerCommand(MODID, "/rpcore point set|remove|tp <имя>, /rpcore point list", "rpcore.help.point", 2, false);
            RpCoreAPI.registerCommand(MODID, "/rpcore taste <игрок> [<любимое> <нелюбимое>|reset]", "rpcore.help.taste", 2, false);
            RpCoreAPI.registerCommand(MODID, "/mark id [<текст>|auto|clear], /mark owner <игрок>|clear", "rpcore.help.mark", 2, false);
            RpCoreAPI.registerCommand(MODID, "/rphud", "rpcore.help.rphud", 0, false);
            RpCoreAPI.registerCommand(MODID, "/rptime", "rpcore.help.rptime", 0, false);
            RpCoreAPI.registerCommand(MODID, "/rptime start|stop", "rpcore.help.rptime_start", 2, false);
            RpCoreAPI.registerCommand(MODID, "/rptime sleep <время> <игроки> [all|wounds|food] [online|all|offline]", "rpcore.help.rptime_sleep", 2, false);
            RpCoreAPI.registerCommand(MODID, "/rptime skip <время> <игроки> [all|wounds|food] [online|all|offline]", "rpcore.help.rptime_skip", 2, false);
        });
    }
}
