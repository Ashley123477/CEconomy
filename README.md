
# CEconomy

Unofficial, community-maintained NeoForge 1.21.1 port of [CEconomy](https://github.com/Calemi/CEconomy)
by **Calemi**. This repository is a fork of Calemi's original; CEconomy, its design and its
original code and art are Calemi's work, released under CC0 1.0 (see `LICENSE`). This port is not
affiliated with or endorsed by Calemi.

Minecraft 1.21.1 economy mod for NeoForge. The mod ID and resource namespace are
`ceconomy`; builds produce `ceconomy-<version>.jar`.

The rename changes registry IDs from the previous namespace. Existing worlds and
custom data/resource packs require migration to retain their old mod content.
Configuration files are now `ceconomy-common.toml` and `ceconomy-client.toml`.

Version 1.0.4 uses payload protocol `ceconomy:main:10` (unchanged from 1.0.3); update clients and servers together.
Valuable-item datapacks must contain unique registered item IDs and positive values.
Invalid catalogs reject the reload and preserve the previous catalog. Open wallet
selectors refresh after successful reloads; withdrawals with stale prices are rejected.

Trade-file loading, Google Sheets setup, operator commands and migration details:
[Trade documentation](docs/TRADES.md).

For addons that price or match item variants themselves:
[Matching API](docs/MATCHING_API.md). Providers are enabled only through explicit
buying-post bindings. Matching offers display their actual quantity and total;
ordinary trades retain their existing behavior.

`/trades` opens CEconomy's Trade Finder. Search, filter buying/selling, and page through
items. Exact item/component matches share one card; expand it to browse all locations
with their individual prices, quantities and stock. Location pages are fetched from the
server three at a time; each response contains at most six items and eighteen locations.
Click a location (or a single-location card) to copy its dimension and coordinates. The trading post editor's
Listed/Hidden button controls discovery without disabling trading.
Cards show matching item stock for loaded posts and saved last known stock for unloaded
posts, without loading distant chunks. Admin posts show unlimited stock. Older listings show unknown stock until the post
next loads. Stock counts items in the post, including items held by buying posts.

For mods that add their own region protection:
[Security API](docs/SECURITY_API.md).

## Installation

1. Install Java 21, Minecraft 1.21.1 and NeoForge 21.1.262 or newer for Minecraft 1.21.1.
2. Place `ceconomy-1.0.4.jar` in the client's and server's `mods` folders. Both sides
   must use the same CEconomy version. Remove previous CEconomy JARs first.
3. Launch once to generate configuration files under `config`, then stop before
   editing them. Back up existing worlds before migrating the old namespace.

FTB Teams/Library, Curios and Jade are optional integrations. Google authentication
dependencies are bundled; Google Sheets access is optional.

## Configuration and trading

`config/ceconomy-common.toml` controls currency capacities, local security,
network size, broadcasts and optional Sheets loading. Reducing wallet capacity preserves
existing balances: withdrawals remain available, while new deposits must fit the limit.
`config/ceconomy-client.toml` controls client presentation. Region protection mods still have the final say.

Local trade definitions use `config/calemieconomy/Trades.json`. Operators can run
`/ceconomy trades reload` and link a post with
`/ceconomy trades link <x> <y> <z> <tradeName>`. See [trade setup](docs/TRADES.md)
for the JSON format and optional Google Sheets credentials and configuration.
Remote loading is disabled by default.

To copy an item into a trade definition, hold it in your main hand and run
`/ceconomy trades copyhand` as an operator. Click the copy message in chat, then
paste into the sheet's `stackForSale` cell. All serialized item data is retained;
set trade quantity separately in the `amount` column.

At buying posts, click an eligible inventory item to sell one, Shift-click to sell
its stack, or Ctrl+Shift-click to sell all eligible items. Dynamic single-item
buyers use the same cumulative prices as bulk trading. Dynamic multi-item sets,
zero-priced offers and set prices without an integer unit value use the existing
set-size button. Matching providers supply their own variant prices.
If a combined total exceeds the currency range or the 1,000-set dynamic limit,
the screen shows `Total unavailable`; valid smaller sales remain available.

Trade Finder combines rapid searches and navigation into the newest request,
with at most one response every three server ticks per player, including repeated
`/trades` commands. Closing the screen cancels pending navigation.
Players in Creative mode also see hidden trading posts in `/trades`.

## Building

Use a Java 21 JDK:

```powershell
./gradlew.bat build
./gradlew.bat runGameTestServer
./gradlew.bat runTradeGameTestServer
```

On Windows x64 clients the mod loads a small bundled GLFW library that stops a window focus crash. It is unpacked to `.ceconomy/natives` in the game folder. The source is in `tools/glfw/client_guard.c`, and `updateBundledGlfwGuard` rebuilds it with CMake 3.24+ and the Visual Studio 2022 C++ tools.
