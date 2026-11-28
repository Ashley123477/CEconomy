package com.ashley.ceconomy.api.trade;

import com.ashley.ceconomy.api.currency.CurrencyHelper;
import com.ashley.ceconomy.api.currency.inventory.*;
import com.ashley.ceconomy.api.currency.network.CurrencyNetworkHelper;
import com.ashley.ceconomy.api.security.*;
import com.ashley.ceconomy.block.entity.TradingPostBlockEntity;
import com.ashley.ceconomy.event.ItemTradeEvent;
import com.ashley.ceconomy.item.WalletItem;
import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.trades.TradeRow;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import java.util.*;

/** Server-owned quote/commit boundary. No mutation occurs while constructing or validating a plan. */
public final class TradeQuoteService {
    public static final int LIFETIME_TICKS = 100;
    private static final TradeMatchRegistry.Registration EXACT = new TradeMatchRegistry.Registration((context, candidates, requested) -> {
        if(context.basePrice()<=0 || context.itemsPerSet()<=0 || context.basePrice()%context.itemsPerSet()!=0)
            return new TradeMatchProvider.Offer(List.of(), "Use the configured set-size trade");
        var selections=new ArrayList<TradeMatchProvider.Selection>();int remaining=requested;
        for(var candidate:candidates)if(remaining>0 && ItemStack.isSameItemSameComponents(candidate.stack(),context.template())) {
            int count=Math.min(remaining,candidate.stack().getCount());remaining-=count;
            selections.add(new TradeMatchProvider.Selection(candidate.slot(),count,context.basePrice()/context.itemsPerSet()));
        }
        return new TradeMatchProvider.Offer(selections, "Exact item offer");
    }, 0);
    static TradeMatchRegistry.Registration registration(TradingPostBlockEntity post) {
        return post.getMatchBinding()==null?EXACT:TradeMatchRegistry.get(post.getMatchBinding().providerId());
    }
    static boolean usesDynamicPricing(TradingPostBlockEntity post) {
        return post.getMatchBinding() == null && post.getPriceState().dynamic();
    }
    static long exactPrice(TradingPostBlockEntity post, int quantity, long fixedTotal) {
        if (!usesDynamicPricing(post)) return fixedTotal;
        require(quantity % post.getTradeAmount() == 0, "Use the configured set-size trade");
        return post.getBulkTradePrice(quantity / post.getTradeAmount());
    }
    public record Display(UUID id, int quantity, long price, String label, int lifetimeTicks) {}
    public static final class Quote {
        private final UUID id = UUID.randomUUID();
        private final TradingPostBlockEntity post;
        private final ServerPlayer player;
        private final TradeMatchRegistry.Registration registration;
        private final CompoundTag configuration;
        private final List<ItemStack> sources, stock, stockAfter;
        private final ItemStack wallet;
        private final ItemCurrencyInventory walletCurrency;
        private final ICurrencyInventoryBlock bank;
        private final long walletBalance, bankBalance, expires;
        private final int requested, quantity;
        private final long price;
        private final TradeMatchProvider.Offer offer;
        private final Map<Integer, Integer> selectedItems;
        private boolean used;
        private Quote(TradingPostBlockEntity post, ServerPlayer player, TradeMatchRegistry.Registration registration,
                      CompoundTag configuration, List<ItemStack> sources, List<ItemStack> stock, List<ItemStack> stockAfter,
                      ItemStack wallet, ItemCurrencyInventory walletCurrency, ICurrencyInventoryBlock bank,
                      int requested, int quantity, long price, TradeMatchProvider.Offer offer, Map<Integer, Integer> selectedItems) {
            this.post = post; this.player = player; this.registration = registration; this.configuration = configuration;
            this.sources = sources; this.stock = stock; this.stockAfter = stockAfter; this.wallet = wallet;
            this.walletCurrency = walletCurrency; this.bank = bank; this.requested = requested;
            this.quantity = quantity; this.price = price; this.offer = offer;
            this.selectedItems = selectedItems == null ? null : Map.copyOf(selectedItems);
            walletBalance = walletCurrency.getCurrency(); bankBalance = bank == null ? 0 : bank.getCurrencyInventory().getCurrency();
            expires = post.getLevel().getGameTime() + LIFETIME_TICKS;
        }
        public Display display() { return new Display(id, quantity, price, offer.label(), LIFETIME_TICKS); }
    }
    private TradeQuoteService() {}
    private static void require(boolean valid, String reason) {
        if (!valid) throw new IllegalArgumentException(reason);
    }
    static void validatePost(TradingPostBlockEntity post, ServerPlayer player) {
        require(post.getLevel() == player.level() && player.server.isSameThread(), "Server-thread quote required");
        require(!post.isRemoved() && player.level().getBlockEntity(post.getBlockPos()) == post
                && player.distanceToSqr(post.getBlockPos().getCenter()) <= 64 && !player.isRemoved()
                && player.isAlive() && !player.isSpectator(), "Post unavailable");
        require(post.isTradeValid() && post.isBuyMode(), "Buyer not configured");
        require(SecurityHelper.canAccess(player, post, SecurityAction.USE), "Access denied");
    }
    static CompoundTag configuration(TradingPostBlockEntity post) {
        var tag = new CompoundTag();
        tag.put("Stack", post.getTradeStack().saveOptional(post.getLevel().registryAccess()));
        tag.putString("FileKey", post.getFileKey()); tag.putInt("Amount", post.getTradeAmount());
        tag.putLong("Price", post.getTradePrice()); tag.putBoolean("Admin", post.isAdminMode());
        if (usesDynamicPricing(post)) {
            var pricing = new CompoundTag();
            post.getPriceState().save(pricing);
            // Tick progress does not affect a quote until recovery changes its price.
            pricing.remove("PriceRecoveryTicks");
            tag.put("DynamicPricing", pricing);
        }
        if(post.getMatchBinding()!=null)tag.put("Binding", post.getMatchBinding().save());
        tag.putLong("WalletCapacity", com.ashley.ceconomy.config.CEconomyConfig.COMMON.walletCurrencyCapacity.get());
        tag.putLong("BankCapacity", com.ashley.ceconomy.config.CEconomyConfig.COMMON.bankCurrencyCapacity.get());
        return tag;
    }
    /** Worn armour (player inventory slots 36-39) is never offered to a trade. */
    public static boolean isArmorSlot(int slot) {
        return slot >= net.minecraft.world.entity.player.Inventory.INVENTORY_SIZE
                && slot < net.minecraft.world.entity.player.Inventory.INVENTORY_SIZE + 4;
    }
    static List<ItemStack> snapshot(Container container) {
        List<ItemStack> list = new ArrayList<>();
        for (int i = 0; i < container.getContainerSize(); i++) list.add(container.getItem(i).copy());
        return list;
    }
    static boolean unchanged(Container container, List<ItemStack> snapshot) {
        if (container.getContainerSize() != snapshot.size()) return false;
        for (int i = 0; i < snapshot.size(); i++)
            if (!ItemStack.matches(container.getItem(i), snapshot.get(i))) return false;
        return true;
    }
    private static TradeMatchProvider.Offer ask(TradingPostBlockEntity post, ServerPlayer player,
                                               TradeMatchRegistry.Registration registration,
                                               List<ItemStack> sources, ItemStack wallet, int requested, Map<Integer, Integer> selectedItems) {
        List<TradeMatchProvider.Candidate> candidates = new ArrayList<>();
        for (int i = 0; i < sources.size(); i++) {
            if (!sources.get(i).isEmpty() && !isArmorSlot(i) && player.getInventory().getItem(i) != wallet
                    && ItemStack.isSameItem(sources.get(i), post.getTradeStack())
                    && (selectedItems == null || selectedItems.containsKey(i)))
                candidates.add(new TradeMatchProvider.Candidate(i, selectedItems == null ? sources.get(i)
                        : sources.get(i).copyWithCount(selectedItems.get(i))));
        }
        var context = new TradeMatchProvider.Context(player.getUUID(), player.level().dimension().location(),
                post.getBlockPos(), post.getFileKey(), post.getTradeStack(), post.getTradeAmount(), post.getTradePrice(),
                post.isAdminMode(), post.getMatchBinding()==null?new CompoundTag():post.getMatchBinding().options());
        return Objects.requireNonNull(registration.provider().quote(context, List.copyOf(candidates), requested));
    }
    public static Quote quote(TradingPostBlockEntity post, ServerPlayer player, int sets) {
        synchronized (TradeMatchRegistry.class) {
            require(sets >= 1 && sets <= 1000, "Invalid quantity");
            return quoteLocked(post, player, Math.multiplyExact(sets, post.getTradeAmount()), null);
        }
    }
    /** Exact inventory slots/counts selected by the server's selling screen; never substitutes variants. */
    public static Quote quoteItems(TradingPostBlockEntity post, ServerPlayer player, Map<Integer, Integer> selectedItems) {
        synchronized (TradeMatchRegistry.class) {
            require(selectedItems != null && !selectedItems.isEmpty() && selectedItems.size() <= 41, "Invalid selection");
            int requested = 0;
            for (var entry : selectedItems.entrySet()) {
                require(entry.getKey() >= 0 && entry.getKey() < player.getInventory().getContainerSize()
                        && entry.getValue() > 0 && entry.getValue() <= player.getInventory().getItem(entry.getKey()).getCount(), "Invalid selected stack");
                requested = Math.addExact(requested, entry.getValue());
            }
            return quoteLocked(post, player, requested, selectedItems);
        }
    }
    private static Quote quoteLocked(TradingPostBlockEntity post, ServerPlayer player, int requested, Map<Integer, Integer> selectedItems) {
        validatePost(post, player);
        require(requested > 0 && requested <= 1_000_000, "Quantity exceeds quote limit");
        var binding = post.getMatchBinding();
        var registration = registration(post);
        require(registration != null, "Matching provider unavailable");
        var wallet = CurrencyHelper.getCurrentWallet(player);
        require(wallet.getItem() instanceof WalletItem, "Wallet required");
        // Reading a quote must not normalize or clamp an existing wallet balance.
        var walletCurrency = new ItemCurrencyInventory(com.ashley.ceconomy.config.CEconomyConfig.COMMON.walletCurrencyCapacity.get(), wallet);
        var sources = snapshot(player.getInventory());
        var stock = snapshot(post);
        var config = configuration(post);
        var offer = ask(post, player, registration, sources, wallet, requested, selectedItems);
        require(offer.label().length() <= 128 && offer.selections().size() <= sources.size(), "Invalid offer size");
        Set<Integer> selected = new HashSet<>();
        List<ItemStack> purchased = new ArrayList<>();
        int quantity = 0; long price = 0;
        for (var selection : offer.selections()) {
            int slot = selection.slot();
            require(slot >= 0 && slot < sources.size() && selected.add(slot), "Invalid or repeated source slot");
            var source = sources.get(slot);
            require(!source.isEmpty() && !isArmorSlot(slot) && player.getInventory().getItem(slot) != wallet
                    && ItemStack.isSameItem(source, post.getTradeStack()), "Ineligible source item");
            require(selection.count() > 0 && selection.count() <= source.getCount(), "Invalid consumption count");
            require(selectedItems == null || selectedItems.getOrDefault(slot, 0) == selection.count(), "Selection changed");
            require(selection.unitPrice() > 0 && selection.unitPrice() <= TradeRow.MAX_PRICE, "Invalid unit price");
            quantity = Math.addExact(quantity, selection.count());
            price = Math.addExact(price, Math.multiplyExact(selection.unitPrice(), (long) selection.count()));
            purchased.add(source.copyWithCount(selection.count()));
        }
        require(quantity > 0 && quantity <= requested && (quantity == requested
                || binding != null && binding.policy() == TradeMatchBinding.PartialPolicy.ALLOW_PARTIAL), "Insufficient matching items");
        require(selectedItems == null || quantity == requested && selected.size() == selectedItems.size(), "Incomplete selection");
        price = exactPrice(post, quantity, price);
        var stockAfter = stock.stream().map(ItemStack::copy).collect(java.util.stream.Collectors.toCollection(ArrayList::new));
        if (!post.isAdminMode()) for (var stack : purchased) require(insert(stockAfter, stack), "Buyer stock full");
        ICurrencyInventoryBlock bank = post.isAdminMode() ? null : CurrencyNetworkHelper.getConnectedBankWithMostCurrency(post.getLocation());
        require(post.isAdminMode() || bank != null && bank.getCurrencyInventory().canWithdrawCurrency(price), "Buyer funds insufficient");
        require(walletCurrency.canDepositCurrency(price), "Wallet capacity insufficient");
        require(unchanged(player.getInventory(), sources) && unchanged(post, stock) && config.equals(configuration(post))
                && registration == registration(post), "State changed while quoting");
        return new Quote(post, player, registration, config, sources, stock, stockAfter, wallet, walletCurrency,
                bank, requested, quantity, price, offer, selectedItems);
    }
    private static boolean insert(List<ItemStack> stock, ItemStack incoming) {
        int remaining = incoming.getCount();
        for (int pass = 0; pass < 2; pass++) for (int slot = 0; slot < stock.size(); slot++) {
            var target = stock.get(slot);
            if (pass == 0 && !target.isEmpty() && ItemStack.isSameItemSameComponents(target, incoming)) {
                int added = Math.min(remaining, Math.max(0, target.getMaxStackSize() - target.getCount()));
                target.grow(added); remaining -= added;
            } else if (pass == 1 && target.isEmpty()) {
                int added = Math.min(remaining, incoming.getMaxStackSize());
                stock.set(slot, incoming.copyWithCount(added)); remaining -= added;
            }
            if (remaining == 0) return true;
        }
        return false;
    }
    public static boolean commit(Quote quote, TradingPostBlockEntity post, ServerPlayer player) {
        return commit(quote, post, player, true);
    }
    public static boolean commit(Quote quote, TradingPostBlockEntity post, ServerPlayer player, boolean playSound) {
        synchronized (TradeMatchRegistry.class) { return commitLocked(quote, post, player, playSound); }
    }
    private static boolean commitLocked(Quote quote, TradingPostBlockEntity post, ServerPlayer player, boolean playSound) {
        if (quote == null || quote.used || quote.post != post || quote.player != player) return false;
        quote.used = true;
        try {
            validatePost(post, player);
            require(post.getLevel().getGameTime() < quote.expires, "Quote expired");
            require(quote.configuration.equals(configuration(post))
                    && quote.registration == registration(post), "Configuration changed");
            require(unchanged(player.getInventory(), quote.sources) && unchanged(post, quote.stock)
                    && CurrencyHelper.getCurrentWallet(player) == quote.wallet, "Inventory changed");
            require(quote.walletCurrency.getCurrency() == quote.walletBalance && quote.walletCurrency.canDepositCurrency(quote.price), "Wallet changed");
            require(post.isAdminMode() || quote.bank != null
                    && quote.bank == CurrencyNetworkHelper.getConnectedBankWithMostCurrency(post.getLocation())
                    && quote.bank.getCurrencyInventory().getCurrency() == quote.bankBalance
                    && quote.bank.getCurrencyInventory().canWithdrawCurrency(quote.price), "Bank changed");
            var fresh = ask(post, player, quote.registration, quote.sources, quote.wallet, quote.requested, quote.selectedItems);
            require(fresh.equals(quote.offer), "Offer changed");
            // Providers are outside CEconomy: recheck after the callback as well.
            validatePost(post, player);
            require(quote.configuration.equals(configuration(post)) && unchanged(player.getInventory(), quote.sources)
                    && unchanged(post, quote.stock) && quote.registration == registration(post)
                    && quote.walletCurrency.getCurrency() == quote.walletBalance
                    && (quote.bank == null || quote.bank.getCurrencyInventory().getCurrency() == quote.bankBalance
                        && quote.bank == CurrencyNetworkHelper.getConnectedBankWithMostCurrency(post.getLocation())), "State changed during validation");
        } catch (RuntimeException error) {
            CEconomyMain.LOGGER.debug("Matching quote rejected: {}", error.getMessage()); return false;
        }
        var sourcesAfter = quote.sources.stream().map(ItemStack::copy)
                .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
        for (var selection : quote.offer.selections()) sourcesAfter.get(selection.slot()).shrink(selection.count());
        if (!TradeTransaction.commit(player, post, quote.wallet, quote.walletCurrency,
                quote.bank == null ? null : quote.bank.getCurrencyInventory(), quote.sources, sourcesAfter,
                quote.stock, quote.stockAfter, quote.walletBalance, quote.bankBalance, quote.price)) return false;
        player.getInventory().setChanged(); post.onSuccessfulTrade(quote.quantity);
        // Notifications occur only after commit. Listener failures cannot undo a completed trade.
        try {
            for (var selection : quote.offer.selections()) NeoForge.EVENT_BUS.post(new ItemTradeEvent.Sell(player,
                    quote.sources.get(selection.slot()).copyWithCount(selection.count()), selection.count()));
        } catch (RuntimeException error) { CEconomyMain.LOGGER.error("Matching trade notification failed after commit", error); }
        if (playSound) player.level().playSound(null, player.getOnPos(), com.ashley.ceconomy.registry.SoundEventRegistry.COIN.get(),
                net.minecraft.sounds.SoundSource.PLAYERS, 0.1F, 1.0F);
        return true;
    }
}
