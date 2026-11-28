# Changelog

Public releases of the NeoForge 1.21.1 port. Development builds made before 1.0.3 are listed in
[`docs/INTERNAL_BUILDS.md`](docs/INTERNAL_BUILDS.md).

## 1.0.4 - changes since 1.0.3

Minecraft **1.21.1 only**, NeoForge 21.1.262 or newer, Java 21. Works with 1.0.3 clients and servers (network protocol `ceconomy:main:10` is unchanged).

### Fixes

- Ownerless blocks can join currency networks again under their usual security rules. 1.0.3 refused them, so CPlots Rent Acceptors could no longer find the bank in their rented plot (for example after a plot reset). Allied players' networks still stay separate.

## 1.0.3 - changes since 1.0.1

Minecraft **1.21.1 only**, NeoForge 21.1.262 or newer, Java 21. The first 1.21.1 release, following 1.0.1 for Forge 1.20.1.

### Port and compatibility

- Port to Minecraft 1.21.1 and NeoForge. This version is NeoForge only.
- Rename the mod to CEconomy and change its mod ID from `ceconomynextgen` to `ceconomy`. Items and blocks from 1.20.1 worlds do not carry over.
- Work with FTB Teams, Curios, Jade and CPlots when they are installed (all optional).
- Clients and servers must use the same CEconomy version (network protocol `ceconomy:main:10`).

### Trading

- Add the Trade Finder (`/trades`) to search every trading post on the server, with a Listed/Hidden option for each post. Entries for posts that no longer exist are removed.
- Add optional Google Sheets loading for trade definitions, and `/ceconomy trades copyhand` for operators.
- Add selling straight from your inventory by clicking items in the bulk trade screen.
- Trades charge the price shown on screen. If the post changed in the meantime (price, amount, mode or item, including item components), the trade is refused.
- Trades never take worn armour.
- Trading posts keep their saved offers while trades load at server start.
- The server enforces the trade broadcast setting and rate-limits matching quotes.

### Banks, wallets and coins

- Improve wallet, Bank and Ender Bank tooltips (hold Alt for controls).
- Banks can no longer be broken while they hold money (creative players can Shift-break them).
- Banks and trading posts resist explosions, withers and the ender dragon. Trading posts drop their stock when broken.
- Withdrawing many coins from a wallet with a full inventory drops normal-size stacks instead of one oversized stack.
- Ender Bank items are returned when the player disconnects or dies with it open.
- Silk Touch coin piles drop all 8 coins. Placing a coin pile by automation needs 8 coins.
- Remove the unused wallet right-click deposit.

### Security and privacy

- Hoppers and item pipes can no longer pull stock out of trading posts.
- Bank balances, slot contents and owner IDs are no longer sent to nearby players. Balance updates go only to players with that bank open.
- Currency networks merge only between blocks of the same owner (or teammates), not allies. If a region protection mod fails to answer, access is denied.
