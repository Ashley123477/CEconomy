package com.ashley.ceconomy.trades;

import com.ashley.ceconomy.block.entity.TradingPostBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.*;

/** Persist offers and stock without loading distant chunks. Loaded posts supply current values. */
public final class TradeDirectory extends SavedData {
    public static final int UNLIMITED_STOCK = -2;
    public record Entry(String dimension, BlockPos pos, ItemStack stack, int amount, long price, boolean buying, boolean quoted,
                        int stock, boolean loaded) {
        public Entry(String dimension, BlockPos pos, ItemStack stack, int amount, long price, boolean buying, boolean quoted) {
            this(dimension, pos, stack, amount, price, buying, quoted, -1, false);
        }
        public Entry(String dimension, BlockPos pos, ItemStack stack, int amount, long price, boolean buying) {
            this(dimension,pos,stack,amount,price,buying,false);
        }
    }
    private record Key(String dimension, BlockPos pos) {}
    private final Map<Key, Entry> entries = new HashMap<>();
    private final Set<Key> hiddenEntries = new HashSet<>();
    private record SearchEntry(Entry entry, String name, String searchable, boolean hidden) {}
    private List<SearchEntry> catalog;
    private record SearchGroup(TradeGroups.Group group, String searchable) {}
    private List<SearchGroup> groups;
    private List<SearchGroup> allGroups;
    private int catalogTick;

    private void changed() {
        catalog = null;
        setDirty();
    }

    public static TradeDirectory get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new Factory<>(TradeDirectory::new, TradeDirectory::load, null), "ceconomy_trade_directory");
    }

    public void update(TradingPostBlockEntity post) {
        if (!(post.getLevel() instanceof ServerLevel level)) return;
        String dimension = level.dimension().location().toString();
        Key key = new Key(dimension, post.getBlockPos());
        if (!post.isTradeValid()) {
            hiddenEntries.remove(key);
            if (entries.remove(key) != null) changed();
            return;
        }
        Entry previous = entries.get(key);
        int stock = post.isAdminMode() ? UNLIMITED_STOCK
                : com.ashley.ceconomy.api.helper.InventoryHelper.countItems(post, post.getTradeStack());
        if (previous != null && previous.amount() == post.getTradeAmount()
                && hiddenEntries.contains(key) == post.isHiddenFromFind()
                && previous.stock() == stock
                && previous.price() == post.getTradePrice() && previous.buying() == post.isBuyMode()
                && previous.quoted() == (post.getMatchBinding() != null)
                && ItemStack.matches(previous.stack(), post.getTradeStack())) return;
        if (post.isHiddenFromFind()) hiddenEntries.add(key);
        else hiddenEntries.remove(key);
        entries.put(key, new Entry(dimension, post.getBlockPos().immutable(), post.getTradeStack().copy(),
                post.getTradeAmount(), post.getTradePrice(), post.isBuyMode(), post.getMatchBinding() != null, stock, false));
        changed();
    }

    public void remove(ServerLevel level, BlockPos pos) {
        Key key = new Key(level.dimension().location().toString(), pos);
        hiddenEntries.remove(key);
        if (entries.remove(key) != null) changed();
    }

    public List<Entry> search(MinecraftServer server, String query, int mode) {
        return search(server, query, mode, false);
    }

    public List<Entry> search(MinecraftServer server, String query, int mode, boolean includeHidden) {
        // Posts invalidate the catalog when their offer or inventory changes. Reconcile chunk
        // load/unload state at most once every two seconds, not on every page request.
        if (catalog == null || server.getTickCount() - catalogTick >= 40) rebuildCatalog(server);
        String needle = query.toLowerCase(Locale.ROOT).trim();
        return catalog.stream()
                .filter(e -> includeHidden || !e.hidden())
                .filter(e -> mode == 0 || e.entry().buying() == (mode == 2))
                .filter(e -> needle.isEmpty() || e.searchable().contains(needle))
                .map(SearchEntry::entry).toList();
    }

    public List<TradeGroups.Group> searchGroups(MinecraftServer server, String query, int mode) {
        return searchGroups(server, query, mode, false);
    }

    public List<TradeGroups.Group> searchGroups(MinecraftServer server, String query, int mode, boolean includeHidden) {
        if (catalog == null || server.getTickCount() - catalogTick >= 40) rebuildCatalog(server);
        String needle = query.toLowerCase(Locale.ROOT).trim();
        return (includeHidden ? allGroups : groups).stream().filter(g -> needle.isEmpty() || g.searchable().contains(needle))
                .map(SearchGroup::group)
                .map(g -> mode == 0 ? g : new TradeGroups.Group(g.locations().stream()
                        .filter(e -> e.buying() == (mode == 2)).toList()))
                .filter(g -> !g.locations().isEmpty()).toList();
    }

    /**
     * Entries for chunks that never load again would be listed forever. At server start, read the
     * saved chunk of every unloaded entry off-thread and drop entries whose chunk is gone or no
     * longer holds a trading post at that position.
     */
    public static void pruneUnloaded(net.neoforged.neoforge.event.server.ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        TradeDirectory directory = get(server);
        for (Entry entry : List.copyOf(directory.entries.values())) {
            var id = net.minecraft.resources.ResourceLocation.tryParse(entry.dimension());
            ServerLevel level = id == null ? null : server.getLevel(net.minecraft.resources.ResourceKey.create(
                    net.minecraft.core.registries.Registries.DIMENSION, id));
            if (level == null || level.hasChunkAt(entry.pos())) continue; // handled by rebuildCatalog
            var chunkPos = new net.minecraft.world.level.ChunkPos(entry.pos());
            level.getChunkSource().chunkMap.read(chunkPos).whenComplete((chunk, error) -> {
                if (error != null) return; // unreadable now; keep the entry and retry next start
                boolean present = chunk.isPresent() && hasTradingPost(chunk.get(), entry.pos());
                if (present) return;
                server.execute(() -> {
                    Key key = new Key(entry.dimension(), entry.pos());
                    // Skip if the chunk loaded meanwhile or the entry was refreshed by a live post.
                    if (level.hasChunkAt(entry.pos()) || directory.entries.get(key) != entry) return;
                    directory.entries.remove(key);
                    directory.hiddenEntries.remove(key);
                    directory.changed();
                });
            });
        }
    }

    private static boolean hasTradingPost(CompoundTag chunk, BlockPos pos) {
        ListTag blockEntities = chunk.getList("block_entities", net.minecraft.nbt.Tag.TAG_COMPOUND);
        for (int i = 0; i < blockEntities.size(); i++) {
            CompoundTag be = blockEntities.getCompound(i);
            if (be.getInt("x") == pos.getX() && be.getInt("y") == pos.getY() && be.getInt("z") == pos.getZ())
                return "ceconomy:trading_post".equals(be.getString("id"));
        }
        return false;
    }

    private void rebuildCatalog(MinecraftServer server) {
        // Reconcile loaded entries, including removals, while leaving unloaded snapshots available.
        for (Entry entry : List.copyOf(entries.values())) {
            var id = net.minecraft.resources.ResourceLocation.tryParse(entry.dimension());
            var level = id == null ? null : server.getLevel(net.minecraft.resources.ResourceKey.create(
                    net.minecraft.core.registries.Registries.DIMENSION, id));
            if (level == null) {
                Key key = new Key(entry.dimension(), entry.pos());
                entries.remove(key); hiddenEntries.remove(key); changed();
            }
            else if (level.hasChunkAt(entry.pos())) {
                if (level.getBlockEntity(entry.pos()) instanceof TradingPostBlockEntity post) update(post);
                else remove(level, entry.pos());
            }
        }
        catalog = entries.values().stream()
                .map(e -> {
                    var level = server.getLevel(net.minecraft.resources.ResourceKey.create(
                            net.minecraft.core.registries.Registries.DIMENSION,
                            net.minecraft.resources.ResourceLocation.parse(e.dimension())));
                    return new Entry(e.dimension(), e.pos(), e.stack(), e.amount(), e.price(), e.buying(),
                            e.quoted(), e.stock(), level != null && level.hasChunkAt(e.pos()));
                })
                .map(e -> {
                    String name = e.stack().getHoverName().getString();
                    return new SearchEntry(e, name, (name + " " +
                            net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(e.stack().getItem()))
                            .toLowerCase(Locale.ROOT), hiddenEntries.contains(new Key(e.dimension(), e.pos())));
                })
                .sorted(Comparator.comparing(SearchEntry::name)
                        .thenComparingLong(e -> e.entry().price()).thenComparing(e -> e.entry().dimension())
                        .thenComparingLong(e -> e.entry().pos().asLong())).toList();
        catalogTick = server.getTickCount();
        var searchText = new IdentityHashMap<ItemStack, String>();
        for (var row : catalog) searchText.put(row.entry().stack(), row.searchable());
        groups = TradeGroups.group(catalog.stream().filter(e -> !e.hidden()).map(SearchEntry::entry).toList()).stream()
                .map(g -> new SearchGroup(g, searchText.get(g.stack()))).toList();
        allGroups = TradeGroups.group(catalog.stream().map(SearchEntry::entry).toList()).stream()
                .map(g -> new SearchGroup(g, searchText.get(g.stack()))).toList();
    }

    private static TradeDirectory load(CompoundTag tag, HolderLookup.Provider provider) {
        TradeDirectory directory = new TradeDirectory();
        ListTag list = tag.getList("Entries", 10);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag row = list.getCompound(i);
            ItemStack stack = ItemStack.parseOptional(provider, row.getCompound("Stack"));
            if (stack.isEmpty()) continue;
            Entry e = new Entry(row.getString("Dimension"), BlockPos.of(row.getLong("Pos")), stack,
                    row.getInt("Amount"), row.getLong("Price"), row.getBoolean("Buying"), row.getBoolean("Quoted"),
                    row.contains("Stock", 3) ? row.getInt("Stock") : -1, false);
            Key key = new Key(e.dimension(), e.pos());
            directory.entries.put(key, e);
            if (row.getBoolean("Hidden")) directory.hiddenEntries.add(key);
        }
        return directory;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag list = new ListTag();
        for (Entry e : entries.values()) {
            CompoundTag row = new CompoundTag();
            row.putString("Dimension", e.dimension()); row.putLong("Pos", e.pos().asLong());
            row.put("Stack", e.stack().saveOptional(provider)); row.putInt("Amount", e.amount());
            row.putLong("Price", e.price()); row.putBoolean("Buying", e.buying()); row.putBoolean("Quoted",e.quoted());
            row.putInt("Stock", e.stock());
            row.putBoolean("Hidden", hiddenEntries.contains(new Key(e.dimension(), e.pos())));
            list.add(row);
        }
        tag.put("Entries", list); return tag;
    }
}
