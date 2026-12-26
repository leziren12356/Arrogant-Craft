package dev.arrogant.modes;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.logging.LogUtils;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

@Mod(ArrogantModes.ID)
public final class ArrogantModes {
    public static final String ID = "arrogant_modes";
    static final Logger LOG = LogUtils.getLogger();

    // All mutable state below belongs to the server thread. A reload can process nested commands.
    private boolean switching;
    private String warning;

    public ArrogantModes(IEventBus modBus) {
        ModeContent.register(modBus);
        modBus.addListener(ModeSync::register);
        IEventBus game = NeoForge.EVENT_BUS;
        game.addListener(this::registerCommands);
        game.addListener(this::started);
        game.addListener(this::stopped);
        game.addListener(this::login);
    }

    static Path defaultPath() {
        return FMLPaths.CONFIGDIR.get().resolve("arrogant_modes/default-mode.txt");
    }

    private static Path worldPath(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve("data/arrogant_modes.txt");
    }

    private static boolean maySelect(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        return source.hasPermission(2) || (player != null && !source.getServer().isDedicatedServer()
                && source.getServer().isSingleplayerOwner(player.getGameProfile()));
    }

    private void registerCommands(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("acmode")
                .executes(ctx -> status(ctx.getSource()))
                .then(Commands.literal("status").executes(ctx -> status(ctx.getSource())));
        for (PackMode mode : PackMode.values()) {
            root.then(Commands.literal(mode.id()).executes(ctx -> select(ctx.getSource(), mode)));
        }
        event.getDispatcher().register(root);
    }

    private Component message() {
        PackMode current = PackMode.current();
        String suffix = switching ? "（正在刷新配方）" : warning == null ? "" : "。注意：" + warning;
        return Component.literal("整合包模式：" + current.title() + "（" + current.id() + "）" + suffix);
    }

    private int status(CommandSourceStack source) {
        source.sendSuccess(this::message, false);
        return 1;
    }

    private int select(CommandSourceStack source, PackMode target) {
        if (!maySelect(source)) {
            source.sendFailure(Component.literal("只有单人存档主人或拥有 2 级权限的管理员可以更改整合包模式。"));
            return 0;
        }
        if (switching) {
            source.sendFailure(Component.literal("整合包模式正在切换，请稍后再试。"));
            return 0;
        }
        MinecraftServer server = source.getServer();
        if (target != PackMode.current() || warning != null) {
            source.sendSuccess(() -> Component.literal("准备切换为" + target.title() + "，正在刷新配方…"), false);
        }
        if (!apply(server, target, false)) {
            source.sendFailure(Component.literal(warning));
            return 0;
        }
        server.getPlayerList().broadcastSystemMessage(Component.literal(
                "当前世界已使用" + target.title() + "模式。配方与战斗参数已生效，无需重启。"), false);
        return 1;
    }

    private void started(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        PackMode.publish(PackMode.CLASSIC);
        warning = null;
        try {
            // Only read the title-screen choice when this world has no recorded mode.
            PackMode selected = ModeStore.read(worldPath(server), null);
            if (selected == null) selected = ModeStore.read(defaultPath(), PackMode.CLASSIC);
            apply(server, selected, true);
        } catch (IOException e) {
            warning = "无法读取模式文件，未覆盖原设置。请检查日志，用 /acmode 指定模式后重新保存。";
            LOG.error(warning, e);
        }
    }

    private void stopped(ServerStoppedEvent event) {
        PackMode.publish(PackMode.CLASSIC);
        switching = false;
        warning = null;
    }

    private void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PacketDistributor.sendToPlayer(player, new ModeSync(PackMode.current()));
            player.sendSystemMessage(message());
        }
    }

    /**
     * Called on the Minecraft server thread. Minecraft 1.21.1 drives its task queue
     * during reloadResources here. Complete the reload before writing the world's
     * choice, and roll back the exact previous pack order on any failed commit.
     */
    private boolean apply(MinecraftServer server, PackMode next, boolean startup) {
        if (switching || !server.isSameThread()) throw new IllegalStateException("Invalid mode transition");
        PackRepository repository = server.getPackRepository();
        List<String> before = List.copyOf(repository.getSelectedIds());
        PackMode previous = PackMode.current();
        boolean reloadAttempted = false;
        switching = true;
        try {
            List<String> selected = ModeContent.selectPacks(before, repository.getAvailableIds(), next);
            if (!before.equals(selected) || warning != null) {
                reloadAttempted = true;
                server.reloadResources(selected).join();
            }
            // RecipeManager can log malformed JSON without failing the reload future.
            // Verify our own recipes before committing any mode pack or a switch back.
            if (next != PackMode.CLASSIC || reloadAttempted) {
                ModeItems.verifyRecipes(server.getRecipeManager(), next);
            }
            Path file = worldPath(server);
            if (!startup || !Files.exists(file)) ModeStore.write(file, next);
            PackMode.publish(next);
            warning = null;
            LOG.info("Arrogant Craft mode = {}, data reload = {}", next.id(), reloadAttempted);
        } catch (Exception failure) {
            LOG.error("Failed to apply mode {}", next.id(), failure);
            warning = "模式切换失败，保留原设置。请查看日志后重试。";
            if (startup) warning = "启动时无法应用模式，配方可能与战斗设置不一致。请检查日志后重新选择模式。";
            if (reloadAttempted) {
                try {
                    server.reloadResources(before).join();
                } catch (RuntimeException rollback) {
                    LOG.error("Unable to restore the previous pack selection", rollback);
                    warning = "模式切换及回退失败。请检查日志，修复数据包后重启世界或服务器。";
                }
            }
            PackMode.publish(previous);
            return false;
        } finally {
            switching = false;
        }
        if (!startup) {
            PacketDistributor.sendToAllPlayers(new ModeSync(next));
        }
        return true;
    }
}
