# CEconomy 1.21.1 trade definitions

CEconomy 1.0.4 targets NeoForge 21.1.262 and works with Minecraft/NeoForge alone.
Local JSON is the default source. Remote loading is optional and disabled by default;
no spreadsheet, server-specific definitions or machine paths ship in its defaults.
FTB Teams/Library and Curios are optional integrations, not required dependencies.

## Player trade discovery

`/trades` opens a searchable GUI for every player. Search for item names or IDs
inside the GUI; there are no command arguments or subcommands.
Buying/Selling describes the post's action; each card shows the quantity, total
price per trade, dimension and coordinates. Clicking copies the location.
Exact item/component matches share one card with a full location count. Expand a
card to fetch locations three at a time. Each response contains at most six items
and eighteen locations, regardless of the number of listed posts. Location
navigation shares the existing response throttle and closing cancels pending pages.
The panel uses a dark/teal design and scales to the window.
It refreshes while open and requires no external UI mod.
Search, filter, page and repeated-open requests share a three-server-tick response
limit. The server retains only the newest pending request and sends it without
waiting for the client's next refresh; closing cancels pending navigation.

Inventory-click sales at unbound dynamic single-item buyers use cumulative bulk
pricing for one, stack and all gestures. The all-items value is a separate server
total, not the sum of independently quoted stack prices. Dynamic multi-item sets
retain the set-size button so fractional sets cannot avoid price changes.
Overflowing combined values show `Total unavailable` while preserving individual
stack values and valid smaller sales. Dynamic sales share the 1,000-set bulk limit.
Payload protocol is `ceconomy:main:9`; update both sides together.

In a trading post's editor, click **Listed** to hide it from discovery, or
**Hidden** to list it again. The server requires the same open editor, proximity
and CONFIGURE permission as other trade settings. Hidden posts can still trade
normally. The preference is stored on the block and synced to clients; older
posts default to listed. File-definition reloads retain this preference.

The world saves a discovery directory in `data/ceconomy_trade_directory.dat`.
Existing posts join it when their chunks first load after installing this version.
Unloaded posts retain their last known offer; searches do not force-load chunks.
Loaded posts supply current prices, and hidden, invalid and destroyed posts are
removed. Distant offers may change when their chunks next load, so the actual
post remains authoritative for prices and availability.

## Loading and linking

Local definitions live at `config/calemieconomy/Trades.json`, retaining the old path.
Use an object keyed by tradeName, with these fields:

```json
{
  "example": {
    "buyMode": false,
    "adminMode": true,
    "stackForSale": "minecraft:diamond",
    "amount": 1,
    "dynamicPrice": true,
    "startingPrice": 100,
    "priceExtremum": 200,
    "priceVaryRate": 0.5,
    "priceStableRate": 0.25
  }
}
```

An optional tradeName field inside a local entry must match its key. Sheets use the
same ten columns, including tradeName, with a header row. Quoted CSV fields and
multiline SNBT are supported. Unknown item/component IDs, duplicate tradeNames,
malformed data and invalid numeric values reject the entire reload.

A trading post's native NBT `FileKey` links it to a tradeName. CEconomy saves and
loads this itself; BlockMigrator is not needed to retain the link. Operators can
also link a loaded post with `/ceconomy trades link <x> <y> <z> <tradeName>`.
`/ceconomy trades reload` requires permission level 2 and reloads the configured
source. Downloads and file I/O run asynchronously; registry validation and applying
definitions run on the server thread. Overlapping reloads are rejected.

Only a completely validated document is committed. A successful load writes
`config/ceconomy/Trades.last-valid.json` atomically before publishing it. Download,
validation or cache-write failure leaves active definitions and the last-valid cache
unchanged. In sheet mode startup prefers this cache, falls back to the local file,
then optionally downloads fresh definitions. In local mode it prefers the local file
and falls back to the cache. If neither is valid, linked posts remain disabled.

When a successful reload removes a FileKey, its post is disabled without removing
the block or clearing inventory, owner, currency or stock. Its offer is retained for
inspection. Reintroducing the key enables it again. Unloaded posts apply the current
catalog when their chunk loads. An explicit empty JSON object or header-only CSV
is a valid empty catalog and disables all linked posts.

## Configuration and Google access

These entries are in the `common` section of `config/ceconomy-common.toml`:

| Setting | Default | Meaning |
| --- | --- | --- |
| tradeSheetEnabled | false | Reload command uses the sheet; false selects local Trades.json. |
| tradeSheetAutoLoad | false | Download on server startup when sheet mode is enabled. |
| tradeSheetId | empty | Your spreadsheet ID, required for Google export/API mode. |
| tradeSheetTab | empty | Your exact tab name, required for Google export/API mode. |
| tradeSheetCsvUrl | empty | Optional HTTPS CSV URL (Google or another host). |
| tradeSheetApi | false | Use authenticated Sheets API instead of CSV. |
| tradeSheetCredentialsFile | empty | Service-account JSON file path for API mode; blank uses the external access token. |

To use Google Sheets, configure tradeSheetId and tradeSheetTab, then explicitly
set tradeSheetEnabled=true. Enable tradeSheetAutoLoad only if you want startup
fetches. The sheet's CSV export must be readable anonymously, or publish the chosen
tab as CSV through **File > Share > Publish to web** and set tradeSheetCsvUrl.
See [Google's publishing instructions](https://support.google.com/docs/answer/183965).
For a general HTTPS CSV endpoint, tradeSheetCsvUrl is sufficient; the sheet ID/tab
may remain blank. Its first row must contain the ten required column names.
Publishing a Google tab exposes its contents publicly; use the API for private data.

For private Sheets API access on a standalone server:

1. Enable the Google Sheets API in your Google Cloud project and create a service
   account. Create/download a JSON key for that account. See Google's
   [service-account key instructions](https://cloud.google.com/iam/docs/creating-managing-service-account-keys).
2. Share the spreadsheet with the JSON file's `client_email` as **Viewer**. Keep the
   sheet private; publishing it is unnecessary. No domain-wide delegation is required.
3. Store the JSON file on the server, readable only by its administrator and server
   process. Keep it outside public downloads, source control, mod JARs and shared
   backups. Configure `tradeSheetCredentialsFile` with its path, not JSON contents.
   Relative paths resolve from the server process working directory; absolute paths
   also work. In TOML use a single-quoted literal string for Windows backslashes.
4. Set `tradeSheetId` and `tradeSheetTab` to your sheet and exact tab name. Set
   `tradeSheetApi=true` and `tradeSheetEnabled=true`. Leave `tradeSheetCsvUrl` blank.
   Enable `tradeSheetAutoLoad` only if startup fetches are wanted. Restart after
   changing config, then run `/ceconomy trades reload` as an operator.

CEconomy bundles Google's supported Java authentication library and requests only
`https://www.googleapis.com/auth/spreadsheets.readonly`. It obtains an OAuth access
token on the trade I/O thread and automatically refreshes expired or nearly expired
tokens before subsequent reloads. A server-owned credential object reuses valid
tokens; no timer or manual token provisioning is needed. Credentials and tokens
are never saved in the last-valid trade cache or logged. Dependencies are privately
relocated to avoid conflicts with Minecraft's libraries; no extra auth mod is needed.
See [Google's Java auth documentation](https://docs.cloud.google.com/java/getting-started/getting-started-with-google-auth-library).

A nonblank credentials path takes precedence over `CECONOMY_GOOGLE_ACCESS_TOKEN`.
An unreadable/malformed key file or failed token exchange rejects the reload without
falling back to another identity. Check server file access, key/account status,
system clock and outbound HTTPS access to `oauth2.googleapis.com` and
`sheets.googleapis.com`. HTTP 403 from Sheets usually requires checking API enablement
and spreadsheet sharing. Errors show fixed authentication messages or HTTP status,
never credential contents or token endpoint bodies. The previous definitions/cache
remain available after failures and across offline restarts.

To rotate a key at the same path, replace the file and restart the server to discard
the in-memory credentials; then revoke the old key. Changing the configured path
selects a new credential object. Keep private keys on the server, not clients.

Alternatively, leave `tradeSheetCredentialsFile` blank and supply an externally
obtained OAuth access token through `CECONOMY_GOOGLE_ACCESS_TOKEN` in the server
process environment. It must have spreadsheet read access and the readonly scope.
Acquisition/refresh for this external-token mode remains external; expired tokens
fail safely. CSV mode ignores both authentication settings. See
[Sheets values.get](https://developers.google.com/workspace/sheets/api/reference/rest/v4/spreadsheets.values/get).

The downloader uses strict UTF-8, an 8 MiB response limit, connection/request
timeouts, HTTP status checks and full-document validation. Keep Google access
permissions and required item mods installed before loading the catalog.

## Pricing and blank cells

Amount must be an integer from 1 through 1,000,000. Starting/extremum prices must
be nonnegative integers up to 9,000,000,000,000,000. Rates must be finite,
nonnegative numbers within that same bound. Dynamic buy-mode trades require
extremum <= starting price; dynamic sell-mode trades require extremum >= starting.
Booleans accept true/false. Blank dynamicPrice explicitly means false; blank
priceStableRate explicitly means zero. Other required fields may not be blank.

The old 1.18.2 TradingPostPrice implementation was inspected: variation and
stabilization are fixed currency increments, not percentages. Buy-mode prices
decrease per successful trade set, sell-mode prices increase, and both stop at the
extremum. Bulk pricing sums successive unrounded prices and rounds the total.
Ordinary reloads preserve current price and recovery progress, clamping only when
new bounds require it. CurrentPrice and PriceRecoveryTicks are saved natively,
alongside the old price fields. Linking a different FileKey starts the new trade's
price state. Fixed-price trades use the configured starting price.

Recovery moves toward starting price every 1,200 loaded server ticks. This replaces
the old nonsaved wall-clock timer with persistent progress; lag or unloaded chunks
pause recovery. Successful transactions change the price only after completing
their stock and currency changes.

## Item conversion

Hold an item in your main hand and run `/ceconomy trades copyhand` as an operator
(permission level 2). Click **Copy held item for trades sheet** in chat, then paste
directly into the sheet's `stackForSale` cell. This exports the item's ID and all
serialized component data, including custom names, lore, owner data and installed
mod components. The exported count is always one; set the trade quantity in the
`amount` column. Your held stack is unchanged. The command verifies the result
with the trade loader before offering it to copy; unsupported data produces an
error instead of an incomplete export.

Both modern `item_id[component=value,...]` and modern serialized ItemStack SNBT
are accepted directly. Legacy `item_id{...}` and legacy serialized stacks are
converted once from Minecraft 1.18.2 data. Top-level count must be one; use amount
for trade quantity. Empty/air stacks and unsupported data cause a tradeName-specific
error, never an empty fallback.

Supported vanilla legacy fields include names, lore, enchantments, damage,
unbreakable, repair cost, model data and standard vanilla item data. Unknown legacy
fields are rejected. Mojang's item fixer handles vanilla data after the explicit
mod adapters extract their fields; leftover unconverted custom data is rejected.
Legacy mod items nested inside vanilla container/entity data are rejected with an
instruction to supply modern components. Etched's nested album records have their
own recursive conversion.

## Optional converters and addon API

Modern components are parsed through the installed mods' registered codecs without
requiring a legacy adapter. Legacy fields that CEconomy cannot convert are rejected
with the tradeName and field, plus an instruction to install an adapter or provide
modern syntax. Data is never intentionally stripped to make an item load.

`TradeItemConverters.registerLegacy(namespace, converter)` lets a compatibility
addon register a converter during mod construction, before servers load trades.
The callback receives the item ResourceLocation, a mutable legacy CompoundTag,
a destination components CompoundTag and the nesting depth. Consume only recognized
legacy fields and encode their exact modern equivalents. Leave unsupported fields
in the legacy tag so core validation rejects them. Throw a descriptive exception
for malformed input. `LegacyTradeItem.legacyStack(stack, depth + 1)` supports recursive
item conversion. Registration rejects duplicate namespace handlers.

`registerComponentValidator(componentId, validator)` optionally adds strict
prevalidation when an installed codec accepts lossy defaults. Registered codecs
still perform the actual component decoding. Adapters must be registered only when
the corresponding mod is loaded and must not reference absent mod classes.

The retained NBT-only adapters are isolated in OptionalTradeItemAdapters and activate
only after mod detection. They have no vendor class imports or required dependencies:

* Etched: music URLs/authors/titles, disc appearance, nested album records.
* Hostile Networks: model IDs, data and iteration progress.
* Playing Cards: owner/deck UUIDs, owner names, skins and card fields.
* Patchouli: guide-book IDs.

Their layouts were verified against installed Etched 5.1.0, Hostile Networks 6.5.1,
Playing Cards 2.0.1 and Patchouli 93 jars. Modern Etched tracks receive explicit
prevalidation because its codec otherwise substitutes default tracks for malformed
entries. Nesting is bounded and nested registered item/component IDs are checked.
Other mods can provide their own separate compatibility addons; CEconomy's core
has no CalemiCrime or CrimeAdditions conversion logic or dependencies.

## Verification

Unit tests preserve legacy conversion, modern syntax, native FileKey persistence,
dynamic pricing/save progress, removed trades, strict validation and asynchronous
failure/cache recovery. Additional tests exercise addon registration and unavailable
adapters. The owned-sheet snapshots remain test-only fixtures; no production code
requires their row count, keys or source URL. Server-specific loot-box conversion
is a test-fixture addon, excluded from the distributed jar.

Standalone GameTests run with Minecraft, NeoForge and CEconomy only, including real
vanilla purchases/sales and pricing, native persistence and operator/reload recovery.
Optional vendor tests use `-PtradeVerificationMods=<test-mod-directory>` and are
compiled from src/tradeIntegration rather than bundled in the release jar. They
verify actual Etched and Hostile Networks component round trips. See
[src/test/resources/trades/README.md](../src/test/resources/trades/README.md) for
fixture provenance and the separate CalemiCrime dependency issue.

Existing configuration files keep user settings when upgrading. Servers that tested
the earlier development defaults should explicitly clear their source settings and
set tradeSheetEnabled=false and tradeSheetAutoLoad=false if they want local-only mode.
