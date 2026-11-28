# Changelog

## 1.0.4

- Let ownerless blocks link to currency networks again under their usual security rules (1.0.3 refused them, which broke CPlots Rent Acceptors finding the plot bank). Allied players' networks still stay separate.

## 1.0.3 (public release)

The first 1.21.1 release on CurseForge, following 1.0.1 for 1.20.1. It includes everything in the internal builds below plus these fixes:

- Hand out withdrawn wallet coins in normal-size stacks; stop hoppers and item pipes pulling stock from trading posts; charge the price shown on screen, refusing the trade if the post changed (including item components).
- Make banks and trading posts immune to withers and the ender dragon; return Ender Bank items when the player disconnects or dies with it open.
- Stop sending bank balances, slot contents and owner UUIDs to nearby clients; send bank balance updates only to players with that bank open.
- Merge currency networks only between the same owner (or teammates), failing closed when a region provider errors.
- Drop all 8 coins from Silk Touch coin piles; require 8 coins for automated pile placement; never take worn armour in trades.
- Keep trading posts' saved offers while trades load at startup; enforce the broadcast setting on the server; rate-limit matching quotes; prune Trade Finder entries for posts that no longer exist.
- Remove the unused wallet right-click deposit. Add one-command CurseForge publishing.
- Advance payload protocol to `ceconomy:main:10`; update clients and servers together.

## Internal builds (never published)

The 1.0.2-1.0.23 entries below are development builds made before the public 1.0.3 release; their numbers overlap with it.

## 1.0.23

- Release the verified wallet preservation, transaction safety and server-paged Trade Finder changes from 1.0.22.
- Add reusable interactive wallet regression fixtures and retain the GUI verification screenshots and server audits.
- Payload protocol remains `ceconomy:main:9`.

## 1.0.22

- Preserve existing wallet balances when capacity is reduced, including partial withdrawals above the new limit.
- Exclude the payment wallet from ordinary sales; share exact transaction commit and rollback checks between ordinary and matching trades.
- Validate ordinary trades on the server, plan stock and player inventory changes before committing, and isolate post-commit notification failures.
- Fetch Trade Finder locations in bounded server-side pages while preserving full counts and the existing request throttle.
- Update installation documentation and advance payload protocol to `ceconomy:main:9`; update clients and servers together.

## 1.0.21

- Add `/ceconomy trades copyhand` for operators: click the chat message to copy the held item's complete data into a trades sheet's `stackForSale` cell.
- Normalize the exported count to one and verify it through the trade loader without changing the held stack.

## 1.0.20

- Allow creative players to break funded banks while holding Shift, respecting region permissions.
- Show the current scroll step in Bank and Ender Bank amount tooltips without holding Alt.

## 1.0.17

- Wrap and constrain bulk-sale errors and inventory tooltips to the window, rendering them once after the screen contents.
- Shorten the checking-status label to avoid overlapping Value, and hide the click-to-sell hint when inventory gestures are unavailable.
- Add a guarded integrated-client GUI fixture and layout regression coverage. Payload protocol remains `ceconomy:main:8`.

## 1.0.16

- Use cumulative bulk pricing for inventory-click sales at unbound dynamic buyers, including the combined sell-all total. Multi-item dynamic sets retain the set-size button to prevent partial-set rounding.
- Send the authoritative combined inventory value and display an unavailable total safely when it overflows or exceeds the dynamic set limit; individual affordable sales remain available.
- Coalesce Trade Finder searches, filters, page navigation and repeated opens to one response per player every three server ticks, retaining the newest pending request.
- Add inventory sale, stale-token, overflow, packet and request-throttling regressions, and replace template README instructions with installation, configuration and testing guidance.
- Advance payload protocol to `ceconomy:main:8`; update clients and servers together.

## 1.0.15

- Updated NeoForge to 21.1.262 and made it the minimum required version.

## 1.0.13

- Group exact item/component matches in `/trades` into one card with an expandable, paged location list. Keep each location's price, quantity, buying/selling mode, quote status and stock.
- Cache the sorted trade directory, send navigation immediately, and show unlimited stock for admin posts.
- Send item components once per group and paginate by items. Require payload protocol `ceconomy:main:7`; update clients and servers together.

## 1.0.11

- Clarify scroll-field tooltips in the trade editor and bulk trade screen: show the value increment normally and the current step while Shift is held, with explicit Shift + Scroll instructions. Scrolling behavior is unchanged.

## 1.0.10

- Replace the Trade Finder's Crimecraft heading with CEconomy branding and remove crime-server styling references from its documentation.

## 1.0.9

- Keep matching quote expiry responsive when the client world is paused or unavailable, using a monotonic client display timer while retaining authoritative server expiry.
- Prevent unavailable-offer text from overlapping the Price label in the matching screen.
- Verify current-menu, proximity and operator restrictions, and exercise the rendered quote screen's request, quantity-change and confirmation paths in an isolated client.
- Preserve wallet fixes and the current `/trades` finder. Publish a distinct release version after a later 1.0.8 rebuild changed its checksum; payload protocol and matching API remain compatible with 1.0.8.

## 1.0.8

- Add an independent server-side trading-post matching API with explicit provider bindings, defensive component snapshots, bounded consumption plans and authoritative expiring quotes.
- Validate and revalidate provider registration, inventory/components, configuration, permissions, stock capacity, bank funding and wallet capacity before exact consumption/payment; reject stale, invalid, conflicting and overflowing offers.
- Preserve purchased variants in finite-buyer stock, retain existing admin-buyer discard behavior and require an explicit partial-sale policy.
- Display server-quoted quantities/prices in bulk trading, with opaque single-use confirmation IDs; mark quote-based offers in discovery, broadcasts and hover information.
- Preserve the concurrent Trade Finder and Listed/Hidden discovery controls, and all 1.0.7 wallet/catalog fixes.
- Advance the payload protocol to `ceconomy:main:4`; update clients and servers together. Generic integration requires CEconomy >=1.0.8.

## 1.0.7

- Validate valuable-item catalogs completely before publication, rejecting missing items, duplicate IDs, nonpositive values and malformed resources while retaining the previous catalog on failed reloads.
- Identify wallet withdrawals by item ID and quoted unit value; reject stale prices, removed outputs and invalid or overflowing requests before spending funds.
- Synchronize catalogs after datapack reloads and refresh open wallet selectors while preserving the selected item when possible.
- Keep wallet balances server authoritative, avoiding speculative client deductions on rejected withdrawals.
- Publish immutable catalogs with indexed item lookups and preserve exact long values in full currency displays.
- Advance the payload protocol to `ceconomy:main:3`; clients and servers must both update.

## 1.0.6

- Updated NeoForge to 21.1.257 and made it the minimum required version.
- Compacted wallet, bank and Ender Bank default tooltips to the current action/amount and a subtle Alt hint, keeping unavailable-state reasons visible.
- Moved control-specific instructions behind Alt with immediate updates while hovered; preserved Shift/Ctrl transactions and final-pass rendering.
- Used neutral text, gray help and narrower wrapping; removed redundant transfer/capacity explanations.

## 1.0.5

- Completed wallet withdrawal and denomination selector tooltips with translated scrolling/modifier instructions, live selected quantity, full currency cost and safe empty-catalog messaging.
- Documented bank and Ender Bank amount, step and capped wallet-transfer behavior without applying wallet item multipliers to currency transfers.
- Rendered these screens' tooltips once after widgets and inventory items, with screen coordinates, consistent hover bounds, wrapping and edge positioning.
- Preserved 1.0.4 server validation, security, rollback, synchronization and release fixes; no payload or transaction behavior changes.

## 1.0.4 (internal build, unrelated to the public 1.0.4)

- Removed currency drops from cancellable bank-break events; successful empty-bank removal uses normal loot and funded banks remain protected.
- Made Ender Bank deposits and withdrawals conserve funds when destinations are full or partially available, and reject invalid requests.
- Registered valuable-item login synchronization and restored gate connectivity after native reload without requiring a power transition.
- Restored local administration with security disabled while preserving authoritative external-provider checks.
- Advertised current linked/dynamic trading-post prices.
- Allowed other wallets to transfer their accepted currency while retaining their item and remaining balance; locked the open wallet against inventory moves and made deposit conversion server authoritative.
- Handled empty withdrawal catalogs safely and synchronized currency/check item components.
- Corrected bank removal state and cleared-owner persistence so actual CPlots tenancy termination survives reload.
- Advanced the network protocol: clients and servers must both use this release.
- Added isolated regressions and an optional integration harness using the released CPlots artifact, without adding a release dependency.

## 1.0.3

- Migrated datapack paths and recipe/loot schemas to Minecraft 1.21.1, including modern common ingredient tags and the bank item ID.
- Enabled raritanium generation with the NeoForge biome modifier.
- Added bank loot and rejected player breaking until the stored bank balance is zero.
- Made banks and trading posts resistant to explosions; trading posts clear and drop actual stock exactly once on removal.
- Restricted purchase storage to the 36 main player slots, leaving failed purchases without financial or stock changes.
- Applied external security decisions to ordinary/bulk trade use and ongoing menu access, reserved local administration for owners, and excluded allies from local bank/post access.
- Documented the optional CPlots tenant-role/security API in `docs/SECURITY_API.md`; external denials apply to unowned blocks and creative players.
- Added isolated gameplay regression tests for resources, stock drops, explosions, purchases, bank breaking and external security roles.

## 1.0.2

- Changed the mod name from CEconomy Next Gen to CEconomy.
- Changed the mod ID and resource namespace from `ceconomynextgen` to `ceconomy`.
- Updated NeoForge to 21.1.253 and made it the minimum required version.
- Added the missing Jade trading-post configuration translation.
- Restored local FileKey trade definitions and native FileKey/price-state persistence.
- Added optional asynchronous Google Sheets/CSV startup loading, operator reloads and last-valid caching.
- Added an optional converter registration API and strict legacy item conversion for vanilla data, Etched, Hostile Networks, Playing Cards and Patchouli.
- Restored dynamic and bulk pricing, disabled deleted definitions safely, and added regression tests.
- Disabled remote sources by default and removed server-specific distributed settings; kept optional integrations optional.
