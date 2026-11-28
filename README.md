
# CEconomy

Unofficial, community-maintained NeoForge 1.21.1 port of [CEconomy](https://github.com/Calemi/CEconomy)
by **Calemi**. This repository is a fork of Calemi's original; CEconomy, its design and its
original code and art are Calemi's work, released under CC0 1.0 (see `LICENSE`). This port is not
affiliated with or endorsed by Calemi.

Minecraft 1.21.1 economy mod for NeoForge. The mod ID and resource namespace are
`ceconomy`; builds produce `ceconomy-<version>.jar`.

Successful `build` runs also copy the release JAR to `../LATEST BUILT JARS`,
replacing older CEconomy JARs there while preserving other mods' files.

The rename changes registry IDs from the previous namespace. Existing worlds and
custom data/resource packs require migration to retain their old mod content.
Configuration files are now `ceconomy-common.toml` and `ceconomy-client.toml`.

Version 1.0.4 uses payload protocol `ceconomy:main:10` (unchanged from 1.0.3); update clients and servers together.
Valuable-item datapacks must contain unique registered item IDs and positive values.
Invalid catalogs reject the reload and preserve the previous catalog. Open wallet
selectors refresh after successful reloads; withdrawals with stale prices are rejected.

Trade-file loading, Google Sheets setup, operator commands and migration details:
[Trade documentation](docs/TRADES.md).

Addon-defined variant matching and authoritative trading-post quotes:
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

CPlots tenant/region integration contract and block lifecycle rules:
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
`config/ceconomy-client.toml` controls client presentation. External region permissions remain authoritative.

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

## Building and testing

Use a Java 21 JDK. From the project directory:

```powershell
./gradlew.bat test check jar
./gradlew.bat runGameTestServer
./gradlew.bat runTradeGameTestServer
```

JUnit covers parsing, catalogs, codecs, display totals and request throttling.
The GameTest tasks exercise transactions and security in the dedicated
`run-game-tests` and `run-standalone-trade-tests` test worlds. Optional vendor and
CPlots verification require their separately supplied JARs; see
[verification notes](docs/VERIFICATION.md).

For interactive client/server GUI checks, run `./gradlew.bat runInteractiveGuiClient`.
It uses only `build/interactive-gui-run`. Create or open a disposable singleplayer
world there with commands enabled. The opt-in fixture creates a platform, replaces
that test player's inventory and nearby blocks, and opens a buyer screen.
F7 cycles dynamic, matching, overflowing, set-only, Finder and wallet regression
fixtures (capacity reduction, protected payment-wallet sale, spare sale and purchase);
F8 cycles
GUI scales; F9 saves a screenshot and logs the server wallet/inventory audit.
F6 clicks at the pointer, allowing Shift+F6 and Ctrl+Shift+F6 to exercise modifier
sale gestures. The fixture source is excluded from release JARs.

CEconomy automatically installs its bundled GLFW window-ownership guard in normal
Windows x64 clients during mod construction. No launcher flags, replacement GLFW,
compiler or extra installation is required. The client extracts the guard into
`.ceconomy/natives` in its game directory and verifies the cached bytes before loading.
Linux/macOS clients and dedicated servers do not load the Windows library.
See [normal-client verification](docs/gui/GLFW_CLIENT_1.0.19.md).

Native development checks use CMake 3.24+ and Visual Studio 2022's C++ tools.
`verifyClientGlfwGuard` tests the bundled guard against Minecraft's stock GLFW;
the interactive launcher runs this check before starting. `updateBundledGlfwGuard`
rebuilds the shipped DLL from `tools/glfw/client_guard.c`. Native development also
downloads official GLFW 3.4 source with a pinned SHA-256 on its first build.
Use `-PinteractiveGuiWorld="New World"` to reopen an existing fixture world directly.

If the Windows wrapper fails because a workspace path contains `&`, invoke it
through Java directly, replacing the final task names as needed:

```powershell
java -cp gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain test check jar
```

Append `--offline` when all dependencies are already cached. The `jar` task stages
the release in `../LATEST BUILT JARS/.staging/ceconomy/jar`. The `build` task
publishes the checked release to `../LATEST BUILT JARS` and removes older
CEconomy JARs from the shared and legacy output folders.
