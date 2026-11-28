# Trading-post matching and quotes (CEconomy 1.0.16)

Minimum integration version: CEconomy 1.0.8, Minecraft 1.21.1, NeoForge 21.1.257.
Client and server must update together. This API contains no domain-specific item logic.
Payload protocol: `ceconomy:main:9`; clients and servers must use matching releases.
The core provider API starts at 1.0.8. Inventory-click selling and the optional
`describe(Context, ItemStack)` display hook require 1.0.13. Inventory selling is
covered by standalone server regressions for one/stack/all selections, exact variant
stock, stale/expired/replayed tokens, dynamic pricing, overflow and payload round trips.
Actual addon and interactive client verification are separate integration checks.
The client display timer uses monotonic elapsed time; server tick expiry remains authoritative.

`InventorySellService.Display.total()` is the server's combined sale value, with
`-1` denoting an unavailable total. Use `totalAvailable()` before formatting it;
individual row values remain available when the combined value overflows.
The three-argument constructor remains available for additive provider prices.
Unbound dynamic single-item buyers instead use cumulative bulk pricing for each
stack and the combined selection. Dynamic multi-item sets use the set-size button.
Provider-bound buyers retain their provider's per-item pricing contract.

## Integration contract

Register a server-side `TradeMatchProvider` using `TradeMatchRegistry.register(ResourceLocation, provider)`.
Providers receive a defensive `Context` and actual component-bearing inventory `Candidate`
snapshots. Return an `Offer` of `Selection(slot, count, unitPrice)` entries and a short display
label. Prices are integer CEconomy currency units per consumed item. CEconomy calculates
the total with checked arithmetic; providers never remove items or move funds.
Unit prices must be positive and <=9,000,000,000,000,000; the summed total must fit a
signed long. Requests are limited to 1–1000 sets and at most 1,000,000 requested items.
Plans contain at most one selection per eligible inventory slot (at most 41).

Bind a provider explicitly to a buying post using `TradingPostBlockEntity.setMatchBinding`
with `TradeMatchBinding(providerId, PartialPolicy.ALL_OR_NOTHING|ALLOW_PARTIAL, options)`.
The binding is saved natively; provider options are a defensive CompoundTag. Operators can
bind/unbind through `/ceconomy matching`. Provider matching is restricted to the configured
trade template's item type. Its components may vary. Unbound trades retain ordinary exact
item/component matching. Binding a provider never broadens other posts or other item types.

`TradeQuoteService.quote(post, player, sets)` validates permissions, quantities, provider,
inventory, finite stock capacity, funding and wallet capacity. It returns an expiring opaque
server `Quote`. `commit(quote, post, player)` checks the same player/post/configuration,
provider registration, inventory/components, wallet, bank and expiration, and requotes the
provider before CEconomy commits the exact consumption and payment. Quotes are single-use.
The client requests a quote and commits only its server-issued ID; client prices and provider
IDs are never transaction authority.

Player sale sources use the existing inventory rule: main inventory, armor and offhand
(41 slots), with only stacks of the configured template item considered. Returned selections
cannot duplicate slots, exceed stack counts or the requested quantity, or use another item.
Partial sales require ALLOW_PARTIAL and accept only the provider's explicit smaller plan;
capacity/funding failures reject the whole offer rather than silently changing it.

Finite-stock buying posts store copies of each consumed stack with its original components.
Server buyers (`adminMode`) discard consumed stock and mint the quoted payment, as existing
admin buying posts do. Finite posts debit the connected bank selected under existing network
rules. No items/funds move until the whole plan fits and can be paid.

Providers execute synchronously on the server thread. They must be pure and bounded, must
not mutate world/player state, and must not retain or mutate supplied snapshots. Use immutable
price tables. Duplicate registration quarantines that ID until an explicit successful
replacement. Missing/conflicted/throwing providers reject trades. Replace providers through
the registry on the server thread when external configuration reloads succeed; failed reloads
retain the last valid registration. Replacement invalidates outstanding quotes. Do not mutate
an already-registered provider's tables in place. Quotes are also re-evaluated at commit.
Quote creation and commit hold the registry monitor, so asynchronous registration changes
cannot race the transaction boundary. World/configuration mutations remain server-thread
operations. The offer lifetime is 100 server ticks (normally five seconds); client countdowns
are advisory and the server expiration is authoritative. A rejected commit consumes that quote.

Components are compared natively with ItemStack matching and serialized with Minecraft's
registry-aware ItemStack codecs where applicable. Providers should read their own registered
components from candidate snapshots; CEconomy does not parse external schemas or copy a blank
template into stock. The generic quote display sends only quantity, total price, a bounded
label, expiration/availability and an opaque ID. It does not need external component codecs.

The bulk screen displays the actual server offer and sends the quote ID on confirmation.
Changing quantities invalidates the displayed offer and requests a new one. Stale inventory,
configuration, prices, permissions or expired quotes reject without committing a transaction.

## Ordinary example

An addon may register a `NamedItemPriceProvider` with a price table keyed by vanilla custom
item names. Bind it only to a post whose template is the intended item. Named and unnamed
variants remain the same registered item; unlisted names are ineligible. The example is generic
and is not automatically registered or enabled.

```java
// In the addon's common setup enqueueWork, once per mod load:
var providerId = ResourceLocation.fromNamespaceAndPath("myaddon", "named_paper");
TradeMatchRegistry.register(providerId,
    new NamedItemPriceProvider(Map.of("Standard", 10L, "Premium", 25L)));

// On a server thread with addon-enforced operator/owner authorization:
post.setTradeStack(new ItemStack(Items.PAPER));
post.setTradeAmount(1);
post.setBuyMode(true);
post.setMatchBinding(new TradeMatchBinding(providerId,
    TradeMatchBinding.PartialPolicy.ALLOW_PARTIAL, new CompoundTag()));

// Successful addon configuration reload: construct/validate a replacement first.
TradeMatchRegistry.reload(providerId,
    () -> new NamedItemPriceProvider(newValidatedImmutablePriceTable));
```

Operator binding: `/ceconomy matching bind <x> <y> <z> myaddon:named_paper partial`
or `all` for all-or-nothing sales. Clear with `/ceconomy matching clear <x> <y> <z>`.
These commands require permission level 2. Addons own their provider implementations and
configuration files; CEconomy does not supply domain-specific tables or a default provider.
Registration/configuration options can be used for an explicitly bound trade's settings.

`quote` throws for unavailable/invalid plans; `commit` returns false on stale state and true
only after payment and consumption. Never retry a consumed Quote; request a new one. Direct
`TradeHelper` calls cannot bypass quote confirmation for bound posts. The UI and old bulk
packet keep ordinary unbound trades on the existing path. Events are post-commit notifications,
emitted per consumed component variant; listener exceptions do not undo completed transactions.
All units have positive quoted prices. Bounds or full stock/funding/capacity reject the whole
provider plan even under ALLOW_PARTIAL; providers may choose fewer eligible items, but CEconomy
does not silently trim a priced plan. Supply a bounded label describing the variant offer.

The Trade Finder and hover/broadcast displays say that a quote is required rather than
advertising the template's fixed price for a matching buyer. Only the bulk quote display
reports an actual variant-dependent quantity and price for the player's current inventory.

CEconomy tests verify the API with generic component-bearing items. Actual addon registration,
component layouts, price configuration and multiplayer integration require separate cross-mod
tests; a mock provider does not establish that integration passed.
