package com.ashley.ceconomy.trades;

import com.ashley.ceconomy.block.entity.TradingPostBlockEntity;
import com.ashley.ceconomy.config.CEconomyConfig;
import com.ashley.ceconomy.main.CEconomyMain;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;

/** All registry decoding, block access and publication occurs on the owning server thread. */
public final class TradeManager {
    private static final Map<MinecraftServer, TradeManager> MANAGERS = new WeakHashMap<>();
    private final MinecraftServer server;
    private final TradeCatalog catalog = new TradeCatalog();
    private final TradeSheetAuthentication authentication = new TradeSheetAuthentication();
    private final Set<TradingPostBlockEntity> posts = Collections.newSetFromMap(new WeakHashMap<>());
    private final ExecutorService io = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "CEconomy trade loading"); thread.setDaemon(true); return thread;
    });
    private final Path local = FMLPaths.CONFIGDIR.get().resolve("calemieconomy/Trades.json");
    private final Path cache = FMLPaths.CONFIGDIR.get().resolve("ceconomy/Trades.last-valid.json");
    private boolean busy;
    private volatile boolean stopped;

    private TradeManager(MinecraftServer server) { this.server = server; }
    public static TradeManager get(MinecraftServer server) {
        return MANAGERS.computeIfAbsent(server, TradeManager::new);
    }

    public void attach(TradingPostBlockEntity post) { posts.add(post); apply(post); }
    public void detach(TradingPostBlockEntity post) { posts.remove(post); }
    public TradeCatalog catalog() { return catalog; }

    private void apply(TradingPostBlockEntity post) {
        // Until the catalog has loaded, keep the post's saved state; load() re-applies every
        // attached post once definitions are committed.
        if (post.getFileKey().isEmpty() || !catalog.ready()) return;
        post.applyDefinition(catalog.definitions().get(post.getFileKey()));
    }

    public static void started(ServerStartedEvent event) {
        if (Boolean.getBoolean("ceconomy.tradeTests")) return;
        TradeManager manager = get(event.getServer());
        manager.busy = true;
        manager.startup().whenComplete((ignored, error) -> manager.onServer(() -> {
            manager.busy = false;
            if (error != null) CEconomyMain.LOGGER.error("CEconomy trade startup failed; retaining saved/cache state: {}", message(error));
            return null;
        }));
    }

    public static void stopped(ServerStoppedEvent event) {
        TradeManager manager = MANAGERS.remove(event.getServer());
        if (manager != null) { manager.stopped = true; manager.io.shutdownNow(); manager.posts.clear(); }
    }

    private CompletableFuture<Void> startup() {
        // In sheet mode preserve the last successful download across an offline restart.
        boolean sheetMode = CEconomyConfig.COMMON.tradeSheetEnabled.get();
        Path preferred = sheetMode ? cache : local;
        Path fallback = sheetMode ? local : cache;
        CompletableFuture<Void> baseline = load(() -> TradeDocument.local(TradeCache.read(preferred)))
                .exceptionallyCompose(error -> {
                    CEconomyMain.LOGGER.warn("Trade baseline {} unavailable/rejected: {}. Trying {}.",
                            preferred.getFileName(), message(error), fallback.getFileName());
                    return load(() -> TradeDocument.local(TradeCache.read(fallback)));
                });
        return baseline.handle((ignored, error) -> {
            if (error != null) CEconomyMain.LOGGER.warn("No valid local trade baseline: {}", message(error));
            return null;
        }).thenCompose(ignored -> onServer(() -> {
            var config = CEconomyConfig.COMMON;
            return config.tradeSheetEnabled.get() && config.tradeSheetAutoLoad.get() ? settings() : null;
        })).thenCompose(settings -> settings == null ? CompletableFuture.completedFuture(null) :
                load(() -> TradeSheetClient.download(settings, authentication)));
    }

    public boolean reload(Consumer<String> reply) {
        if (busy) { reply.accept("A trade reload is already in progress."); return false; }
        busy = true;
        boolean remote = CEconomyConfig.COMMON.tradeSheetEnabled.get();
        TradeSheetClient.Settings settings = settings();
        reply.accept("Loading " + (remote ? "Google Sheets" : "config/calemieconomy/Trades.json") + " asynchronously...");
        load(remote ? () -> TradeSheetClient.download(settings, authentication) : () -> TradeDocument.local(TradeCache.read(local)))
                .whenComplete((ignored, error) -> onServer(() -> {
                    busy = false;
                    if (error != null) {
                        String reason = message(error);
                        CEconomyMain.LOGGER.error("CEconomy trades reload failed; definitions and cache retained: {}", reason);
                        reply.accept("Trade reload failed; previous definitions and cache retained. " + reason);
                    } else reply.accept("Reloaded " + catalog.definitions().size() + " trades; linked trading posts updated.");
                    return null;
                }));
        return true;
    }

    @FunctionalInterface private interface Loader { List<TradeRow> read() throws Exception; }

    private CompletableFuture<Void> load(Loader loader) {
        return TradeReload.run(io, loader::read,
                rows -> onServer(() -> TradeCatalog.validate(rows, server.registryAccess())), cache,
                definitions -> onServer(() -> {
                    catalog.commit(definitions);
                    for (TradingPostBlockEntity post : List.copyOf(posts)) if (!post.isRemoved()) apply(post);
                    CEconomyMain.LOGGER.info("Applied {} validated CEconomy trade definitions", definitions.size());
                    return null;
                }));
    }

    private <T> CompletableFuture<T> onServer(Supplier<T> action) {
        CompletableFuture<T> result = new CompletableFuture<>();
        if (stopped) { result.completeExceptionally(new CancellationException("Server stopped")); return result; }
        server.execute(() -> {
            try {
                if (stopped) throw new CancellationException("Server stopped");
                result.complete(action.get());
            } catch (Throwable e) { result.completeExceptionally(e); }
        });
        return result;
    }

    private static TradeSheetClient.Settings settings() {
        var config = CEconomyConfig.COMMON;
        return new TradeSheetClient.Settings(config.tradeSheetId.get(), config.tradeSheetTab.get(),
                config.tradeSheetCsvUrl.get(), config.tradeSheetApi.get(), config.tradeSheetCredentialsFile.get());
    }

    private static String message(Throwable error) {
        while ((error instanceof CompletionException || error instanceof ExecutionException) && error.getCause() != null)
            error = error.getCause();
        return error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage();
    }

    private static int copyHeldItem(CommandSourceStack source) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) {
            source.sendFailure(Component.translatable("command.ceconomy.trades.copyhand.empty"));
            return 0;
        }
        final String exported;
        try {
            var registries = source.getServer().registryAccess();
            CompoundTag encoded = (CompoundTag) held.copyWithCount(1).save(registries);
            CompoundTag components = encoded.getCompound("components");
            // These codecs accept raw SNBT strings. Preserve that form to avoid registry
            // serialization converting numeric NBT lists into byte/int/long arrays.
            for (var type : List.of(DataComponents.CUSTOM_DATA, DataComponents.ENTITY_DATA,
                    DataComponents.BUCKET_ENTITY_DATA, DataComponents.BLOCK_ENTITY_DATA)) {
                CustomData data = held.get(type);
                if (data != null) {
                    components.putString(BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(type).toString(),
                            data.copyTag().toString());
                }
            }
            if (!components.isEmpty()) encoded.put("components", components);
            exported = encoded.toString();
            // Use the sheet's own parser so the copied data is guaranteed to load intact.
            ItemStack restored = LegacyTradeItem.parse("copyhand", exported, registries);
            if (!ItemStack.isSameItemSameComponents(held, restored)) {
                throw new IllegalArgumentException("Item data changed during export");
            }
        } catch (RuntimeException error) {
            source.sendFailure(Component.translatable("command.ceconomy.trades.copyhand.failed", message(error)));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("command.ceconomy.trades.copyhand.copy")
                .withStyle(style -> style.withColor(ChatFormatting.AQUA).withUnderlined(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, exported))
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                                Component.translatable("command.ceconomy.trades.copyhand.hint")))), false);
        return 1;
    }

    public static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("ceconomy").requires(source -> source.hasPermission(2))
                .then(Commands.literal("trades")
                        .then(Commands.literal("copyhand").executes(context -> copyHeldItem(context.getSource())))
                        .then(Commands.literal("reload").executes(context -> {
                            get(context.getSource().getServer()).reload(text ->
                                    context.getSource().sendSuccess(() -> Component.literal(text), false));
                            return 1;
                        }))
                        .then(Commands.literal("link")
                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                        .then(Commands.argument("tradeName", StringArgumentType.word()).executes(context -> {
                                            var source = context.getSource();
                                            var pos = BlockPosArgument.getLoadedBlockPos(context, "pos");
                                            if (!(source.getLevel().getBlockEntity(pos) instanceof TradingPostBlockEntity post)) {
                                                source.sendFailure(Component.literal("No trading post at that position.")); return 0;
                                            }
                                            TradeManager manager = get(source.getServer());
                                            String key = StringArgumentType.getString(context, "tradeName");
                                            if (!manager.catalog.definitions().containsKey(key)) {
                                                source.sendFailure(Component.literal("Unknown tradeName: " + key)); return 0;
                                            }
                                            post.setFileKey(key); manager.attach(post);
                                            source.sendSuccess(() -> Component.literal("Linked trading post to " + key), false);
                                            return 1;
                                        }))))));
    }
}
