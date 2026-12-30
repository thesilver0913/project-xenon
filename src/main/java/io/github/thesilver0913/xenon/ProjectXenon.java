package io.github.thesilver0913.xenon;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import io.github.thesilver0913.xenon.config.Feature;
import io.github.thesilver0913.xenon.config.XenonConfig;
import io.github.thesilver0913.xenon.loader.XenonLateMixins;

/**
 * Project Xenon本体。KaizPatchX（RTM）への差し替えはすべてMixinで行い、ここでは設定の状態を記録するだけ。
 * acceptableRemoteVersions = "*"：サーバーとクライアントの片側にだけ入っていても接続できるようにする。
 */
@Mod(
    modid = ProjectXenon.MODID,
    name = ProjectXenon.NAME,
    version = Tags.VERSION,
    acceptedMinecraftVersions = "[1.7.10]",
    dependencies = "required-after:RTM",
    acceptableRemoteVersions = "*")
public class ProjectXenon {

    public static final String MODID = "projectxenon";
    public static final String NAME = "Project Xenon";
    public static final Logger LOG = LogManager.getLogger("ProjectXenon");

    @Mod.Instance(MODID)
    public static ProjectXenon instance;

    @Mod.EventHandler
    public void init(cpw.mods.fml.common.event.FMLInitializationEvent event) {
        if (XenonLateMixins.isQueued(Feature.RAIL_PRELOAD)) {
            net.minecraftforge.common.ForgeChunkManager
                .setForcedChunkLoadingCallback(this, io.github.thesilver0913.xenon.server.RailPreload.INSTANCE);
            FMLCommonHandler.instance()
                .bus()
                .register(io.github.thesilver0913.xenon.server.RailPreload.INSTANCE);
            net.minecraftforge.common.MinecraftForge.EVENT_BUS
                .register(io.github.thesilver0913.xenon.server.RailPreload.INSTANCE);
        }
    }

    @Mod.EventHandler
    public void serverStopping(cpw.mods.fml.common.event.FMLServerStoppingEvent event) {
        if (XenonLateMixins.isQueued(Feature.RAIL_PRELOAD)) {
            // 先読みのチケットを保存させない
            io.github.thesilver0913.xenon.server.RailPreload.INSTANCE.releaseAll();
        }
    }

    @Mod.EventHandler
    public void serverStarting(cpw.mods.fml.common.event.FMLServerStartingEvent event) {
        if (XenonLateMixins.isQueued(Feature.TICK_PROFILE)) {
            event.registerServerCommand(new io.github.thesilver0913.xenon.command.XenonCommand());
        }
    }

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        // 遅延Mixinの段階ですでに読んでいれば、その内容を使う
        XenonConfig config = XenonConfig.get();
        StringBuilder sb = new StringBuilder();
        for (Feature feature : Feature.values()) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(feature.key)
                .append('=')
                .append(!config.isEnabled(feature) ? "off" : XenonLateMixins.isQueued(feature) ? "on" : "skipped");
        }
        LOG.info("{} {} loaded. Features: {}", NAME, Tags.VERSION, sb);

        if (config.isEnabled(Feature.MEMORY_GUARD)) {
            io.github.thesilver0913.xenon.guard.MemoryWatch.start(config.memoryWarnPercent());
        }
        if (XenonLateMixins.isQueued(Feature.TRAIN_SLEEP)) {
            io.github.thesilver0913.xenon.server.TrainSleep.configure(config.trainSleepDistance());
        }
        boolean renderGuard = XenonLateMixins.isQueued(Feature.RENDER_GUARD);
        if ((config.isEnabled(Feature.LOAD_GUARD) || config.isEnabled(Feature.MEMORY_GUARD) || renderGuard)
            && event.getSide()
                .isClient()) {
            // チャットに出すのはクライアントだけ（サーバーではログだけ）
            FMLCommonHandler.instance()
                .bus()
                .register(new io.github.thesilver0913.xenon.guard.LoadGuardNotifier(renderGuard));
        }

        if (XenonLateMixins.isQueued(Feature.ASYNC_TEXTURE) && event.getSide()
            .isClient()) {
            FMLCommonHandler.instance()
                .bus()
                .register(new io.github.thesilver0913.xenon.texture.TextureLoader());
        }

        if (XenonLateMixins.isQueued(Feature.SCRIPT_REPLAY) && event.getSide()
            .isClient()) {
            io.github.thesilver0913.xenon.replay.ScriptReplay.configure(config.scriptReplayDistance());
            io.github.thesilver0913.xenon.replay.ScriptReplay replay = new io.github.thesilver0913.xenon.replay.ScriptReplay();
            FMLCommonHandler.instance()
                .bus()
                .register(replay);
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(replay);
        }

        if (XenonLateMixins.isQueued(Feature.TICK_PROFILE)) {
            FMLCommonHandler.instance()
                .bus()
                .register(new io.github.thesilver0913.xenon.profile.TickProfiler());
        }

        if (XenonLateMixins.isQueued(Feature.RIDE_WATCH) && event.getSide()
            .isClient()) {
            // RideWatchはクライアントのクラスを使うので、クライアントのときだけ読み込む
            FMLCommonHandler.instance()
                .bus()
                .register(new io.github.thesilver0913.xenon.ride.RideWatch());
        }

        if (XenonLateMixins.isQueued(Feature.TRAIN_SMOOTH) && event.getSide()
            .isClient()) {
            FMLCommonHandler.instance()
                .bus()
                .register(io.github.thesilver0913.xenon.smooth.TrainSmoothing.INSTANCE);
        }

        if (config.isEnabled(Feature.PROFILE) && event.getSide()
            .isClient()) {
            // RenderProfilerはクライアントのクラスを使うので、クライアントのときだけ読み込む
            FMLCommonHandler.instance()
                .bus()
                .register(new io.github.thesilver0913.xenon.profile.RenderProfiler());
        }
    }
}
