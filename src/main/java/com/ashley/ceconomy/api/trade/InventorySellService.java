package com.ashley.ceconomy.api.trade;

import com.ashley.ceconomy.api.currency.CurrencyHelper;
import com.ashley.ceconomy.block.entity.TradingPostBlockEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import java.util.*;

/** Server-only valuations and exact selections. External providers interpret their own item data. */
public final class InventorySellService {
    public static final int ONE = 0, STACK = 1, ALL = 2;
    public record Row(int slot, ItemStack stack, long each, long total, String name) {
        public Row { stack = stack.copy(); if(name==null || name.length()>256)throw new IllegalArgumentException("Invalid trade name"); }
        @Override public ItemStack stack() { return stack.copy(); }
    }
    /** A total of -1 means the combined sale cannot be represented or exceeds the set limit. */
    public record Display(UUID token, List<Row> rows, int lifetimeTicks, long total) {
        public Display {
            rows = List.copyOf(rows);
            if (rows.size() > 41 || total < -1) throw new IllegalArgumentException("Invalid inventory valuation");
        }
        public Display(UUID token, List<Row> rows, int lifetimeTicks) {
            this(token, rows, lifetimeTicks, sum(rows));
        }
        public int quantity() { return rows.stream().mapToInt(row -> row.stack.getCount()).sum(); }
        public boolean totalAvailable() { return total >= 0; }
    }
    private static long sum(List<Row> rows) {
        try {
            long total = 0;
            for (var row : rows) total = Math.addExact(total, row.total());
            return total;
        } catch (ArithmeticException error) { return -1; }
    }
    public static final class Catalog {
        private final UUID token = UUID.randomUUID();
        private final TradingPostBlockEntity post;
        private final ServerPlayer player;
        private final TradeMatchRegistry.Registration registration;
        private final CompoundTag config;
        private final List<ItemStack> inventory;
        private final List<Row> rows;
        private final long total;
        private final long expires;
        private boolean consumed;
        private Catalog(TradingPostBlockEntity post, ServerPlayer player, TradeMatchRegistry.Registration registration,
                        CompoundTag config, List<ItemStack> inventory, List<Row> rows, long total) {
            this.post=post;this.player=player;this.registration=registration;this.config=config;
            this.inventory=inventory;this.rows=List.copyOf(rows);this.total=total;expires=post.getLevel().getGameTime()+100;
        }
        public Display display() { return new Display(token, rows, (int)Math.max(0, expires-post.getLevel().getGameTime()), total); }
        public boolean valid(TradingPostBlockEntity post, ServerPlayer player) {
            if(consumed || this.post!=post || this.player!=player || post.getLevel().getGameTime()>=expires)return false;
            TradeQuoteService.validatePost(post,player);
            return config.equals(TradeQuoteService.configuration(post))
                    && registration==TradeQuoteService.registration(post)
                    && TradeQuoteService.unchanged(player.getInventory(),inventory);
        }
    }
    private InventorySellService() {}
    public static Catalog catalog(TradingPostBlockEntity post, ServerPlayer player, Catalog existing) {
        synchronized(TradeMatchRegistry.class) {
            TradeQuoteService.validatePost(post,player);
            if(existing!=null && existing.valid(post,player))return existing;
            var registration=TradeQuoteService.registration(post);
            if(registration==null)throw new IllegalArgumentException("Provider unavailable");
            var before=TradeQuoteService.configuration(post);
            var inventory=TradeQuoteService.snapshot(player.getInventory());
            var context=new TradeMatchProvider.Context(player.getUUID(),player.level().dimension().location(),post.getBlockPos(),
                    post.getFileKey(),post.getTradeStack(),post.getTradeAmount(),post.getTradePrice(),post.isAdminMode(),post.getMatchBinding()==null?new CompoundTag():post.getMatchBinding().options());
            List<Row> rows=new ArrayList<>();
            var wallet=CurrencyHelper.getCurrentWallet(player);
            for(int slot=0;slot<inventory.size();slot++) {
                // A one-item gesture cannot complete a multi-item dynamic set.
                if (TradeQuoteService.usesDynamicPricing(post) && post.getTradeAmount() != 1) break;
                var stack=inventory.get(slot);
                if(stack.isEmpty() || TradeQuoteService.isArmorSlot(slot) || player.getInventory().getItem(slot)==wallet || !stack.is(post.getTradeStack().getItem()))continue;
                var single=registration.provider().quote(context,List.of(new TradeMatchProvider.Candidate(slot,stack.copyWithCount(1))),1);
                if(single.selections().isEmpty())continue;
                long each=TradeQuoteService.exactPrice(post, 1, price(single,slot,1));
                var whole=registration.provider().quote(context,List.of(new TradeMatchProvider.Candidate(slot,stack)),stack.getCount());
                long total=TradeQuoteService.exactPrice(post, stack.getCount(), price(whole,slot,stack.getCount()));
                String name=registration.provider().describe(context,stack.copy());
                rows.add(new Row(slot,stack,each,total,name));
            }
            TradeQuoteService.validatePost(post,player);
            if(!before.equals(TradeQuoteService.configuration(post)) || registration!=TradeQuoteService.registration(post)
                    || !TradeQuoteService.unchanged(player.getInventory(),inventory))throw new IllegalArgumentException("Valuation changed");
            long total = sum(rows);
            if (TradeQuoteService.usesDynamicPricing(post) && !rows.isEmpty()) {
                try { total = TradeQuoteService.exactPrice(post, rows.stream().mapToInt(row -> row.stack.getCount()).sum(), 0); }
                catch (IllegalArgumentException | ArithmeticException error) { total = -1; }
            }
            return new Catalog(post,player,registration,before,inventory,rows,total);
        }
    }
    private static long price(TradeMatchProvider.Offer offer,int slot,int count) {
        if(offer.selections().size()!=1)throw new IllegalArgumentException("Invalid slot valuation");
        var selection=offer.selections().getFirst();
        if(selection.slot()!=slot || selection.count()!=count || selection.unitPrice()<=0
                || selection.unitPrice()>com.ashley.ceconomy.trades.TradeRow.MAX_PRICE)throw new IllegalArgumentException("Invalid slot valuation");
        return Math.multiplyExact(selection.unitPrice(),(long)count);
    }
    /** Uses only prices already shown to this player. Changes reject instead of silently changing the offer. */
    public static List<Integer> sell(Catalog catalog, UUID token, TradingPostBlockEntity post, ServerPlayer player, int slot, int mode) {
        synchronized(TradeMatchRegistry.class) {
            if(catalog==null || token==null || !catalog.token.equals(token) || !catalog.valid(post,player)
                    || mode<ONE || mode>ALL || catalog.rows.stream().noneMatch(r->r.slot()==slot))throw new IllegalArgumentException("Stale selection");
            catalog.consumed=true;
            Map<Integer,Integer> selection=new LinkedHashMap<>();long expected=0;
            for(var row:catalog.rows)if(mode==ALL || row.slot()==slot) {
                int count=mode==ONE?1:row.stack.getCount();selection.put(row.slot(),count);
                if (mode != ALL) expected=mode==ONE?row.each():row.total();
            }
            if (mode == ALL) {
                if (catalog.total < 0) throw new IllegalArgumentException("Combined sale unavailable");
                expected = catalog.total;
            }
            var quote=TradeQuoteService.quoteItems(post,player,selection);
            if(quote.display().price()!=expected || !TradeQuoteService.commit(quote,post,player,false))
                throw new IllegalArgumentException("Sale unavailable or changed");
            return List.copyOf(selection.keySet());
        }
    }
}
