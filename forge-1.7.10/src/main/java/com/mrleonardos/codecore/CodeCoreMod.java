package com.mrleonardos.codecore;

import java.io.File;

import net.minecraftforge.common.DimensionManager;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.mrleonardos.codecore.api.CodeApi;
import com.mrleonardos.codecore.api.CorePhase;
import com.mrleonardos.codecore.api.config.ConfigRoles;
import com.mrleonardos.codecore.api.config.ConfigScope;
import com.mrleonardos.codecore.api.config.ConfigSpec;
import com.mrleonardos.codecore.internal.BuiltinRoles;
import com.mrleonardos.codecore.internal.BuiltinServices;
import com.mrleonardos.codecore.internal.CoreRuntimeImpl;
import com.mrleonardos.codecore.internal.ForgePlatform;
import com.mrleonardos.codecore.internal.SideSetup;
import com.mrleonardos.codecore.internal.asset.AssetPlayerEvents;
import com.mrleonardos.codecore.internal.avatar.AvatarConfigSender;
import com.mrleonardos.codecore.internal.avatar.AvatarSettings;
import com.mrleonardos.codecore.internal.command.CoreCommands;
import com.mrleonardos.codecore.internal.config.LegacyLayout;
import com.mrleonardos.codecore.internal.net.CorePackets;
import com.mrleonardos.codecore.internal.permission.adapter.ForgeEssentialsAdapter;
import com.mrleonardos.codecore.internal.permission.adapter.UltraMineAdapter;
import com.mrleonardos.codecore.internal.schedule.ForgeTicks;
import com.mrleonardos.codecore.internal.text.ChatLanguages;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.SidedProxy;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;
import cpw.mods.fml.common.event.FMLServerStoppedEvent;
import cpw.mods.fml.common.event.FMLServerStoppingEvent;

@Mod(
    modid = CoreConstants.MODID,
    name = CoreConstants.MOD_NAME,
    version = Tags.VERSION,
    acceptedMinecraftVersions = CoreConstants.ACCEPTED_MINECRAFT_VERSIONS)
public final class CodeCoreMod {

    public static final Logger LOG = LogManager.getLogger(CoreConstants.MOD_NAME);

    private static final String AVATARS_FILE = "avatars";

    @SidedProxy(
        clientSide = "com.mrleonardos.codecore.internal.client.ClientSetup",
        serverSide = "com.mrleonardos.codecore.internal.DedicatedSetup")
    public static SideSetup side;

    private ForgePlatform platform;
    private CoreRuntimeImpl runtime;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        platform = new ForgePlatform(LOG);
        runtime = new CoreRuntimeImpl(
            event.getModConfigurationDirectory()
                .toPath(),
            platform,
            LOG);
        CodeApi.install(runtime);
        LegacyLayout.report(
            event.getModConfigurationDirectory()
                .toPath(),
            LOG);
        FMLCommonHandler.instance()
            .bus()
            .register(new ForgeTicks(runtime.tickDriver()));
        CorePackets.register();
        LOG.info("CodeCore {} is starting up", Tags.VERSION);
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        runtime.enter(CorePhase.OFFER);
        BuiltinRoles.install(runtime.adapters(), runtime.sections(), platform::isOperator);
        runtime.adapters()
            .offer(new UltraMineAdapter());
        runtime.adapters()
            .offer(new ForgeEssentialsAdapter());
        BuiltinServices.install(runtime);
        CodeApi.commands()
            .register(CoreCommands.root());
        FMLCommonHandler.instance()
            .bus()
            .register(
                new AvatarConfigSender(
                    CodeApi.configs()
                        .open(avatarSpec())));
        FMLCommonHandler.instance()
            .bus()
            .register(new AssetPlayerEvents(runtime.assetServer()));
        FMLCommonHandler.instance()
            .bus()
            .register(new ChatLanguages());
        side.install(runtime);
    }

    private static ConfigSpec<AvatarSettings> avatarSpec() {
        return ConfigSpec.of(CoreConstants.MODID, AVATARS_FILE, AvatarSettings.class)
            .role(ConfigRoles.CORE)
            .scope(ConfigScope.SETTINGS)
            .build();
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        runtime.freeze();
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        runtime.enter(CorePhase.SERVER_START);
        platform.commands()
            .installAll(event);
        runtime.checkDatabases();

        File worldDirectory = DimensionManager.getCurrentSaveRootDirectory();
        if (worldDirectory == null) {
            LOG.warn("World directory is not available at server start, world state configs stay unloaded");
            return;
        }
        runtime.attachWorld(worldDirectory.toPath());
    }

    /**
     * Сервер останавливается.
     *
     * <p>
     * Тика с этого момента нет, и об этом надо сказать раньше соседей: моды дописывают своё состояние
     * именно здесь, а слой баз запрещает держать главный поток, пока тик идёт. Ядро узнаёт о событии
     * первым, потому что соседи объявили его своей зависимостью.
     */
    @Mod.EventHandler
    public void serverStopping(FMLServerStoppingEvent event) {
        runtime.tickDriver()
            .stopped();
    }

    @Mod.EventHandler
    public void serverStopped(FMLServerStoppedEvent event) {
        runtime.detachWorld();
        runtime.closeDatabases();
    }
}
