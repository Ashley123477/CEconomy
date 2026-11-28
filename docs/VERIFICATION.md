# CEconomy 1.0.2 verification

## CEconomy 1.0.9 final source/artifact verification (2026-10-11)

Fresh command: `test runGameTestServer runTradeGameTestServer jar --offline`.
Log: `build/review/release-1.0.9.log`. All 46 JUnit tests, 44 baseline/regression
GameTests and four standalone trade GameTests passed. The added matching packet
regression verifies an authorized nearby current menu is required and that the
matching administration command requires operator level 2. Production source
hashes were unchanged across verification.

Release: `build/libs/ceconomy-1.0.9.jar`.
SHA-256: `A39DB8C4FA80EBE33B98A4806A70DD8CBDD2818EB285A68813811CF16BE4CFB5`.
Source snapshot and evidence hashes: `build/review/ceconomy-1.0.9-source.zip`
and `build/review/ceconomy-1.0.9-manifest.json`.
Minecraft 1.21.1, NeoForge >=21.1.257, protocol `ceconomy:main:4`.

The actual production BulkTradeScreen was GPU-rendered in an isolated Minecraft
client using controlled quote responses and overridden networking seams. The
harness exercised the real initial request, quantity-change callback and button
confirmation path: `QUOTE_PREVIEW_ACTIONS_PASSED requests=2 confirmations=1`.
Log: `build/review/quote-client-verification.log`; screenshots:
`build/quote-preview-run/screenshots/quote-offer.png`, `quote-two-sets.png`,
`quote-confirming.png` and `quote-unavailable.png`. Visual inspection caught and
verified the fix for the unavailable-message/Price-label overlap. This was a
client rendering/action harness, not a connected multiplayer or CalemiCrime test.
Server authority was verified separately by GameTests. No live installation,
original world or playerdata was changed.

Screenshot evidence was corrected after independent review found the original
offer and changed-quantity captures overlapped the startup/loading overlay.
The harness now waits for the overlay to disappear, 40 stable title ticks,
and at least 40 ticks plus 20 actual GUI renders per state. All four images
were recaptured and individually inspected: unobstructed 4 items / 60 RC,
8 items / 120 RC, Confirming, and No available offer. The corrected run logs
`overlayAbsent=true stableGuiFrames=true` for every capture and passes the
same request/confirmation assertions. Only the harness and evidence changed;
the tested 1.0.9 production JAR and its checksum remain unchanged. Source ZIP
and evidence manifest hashes were refreshed after this correction.

The earlier 1.0.8 checksum below describes the original verification artifact.
The currently present 1.0.8 JAR was rebuilt later and has SHA-256
`1A89A443021C494A33FC6FC2718DE1E83F614A687747A5E795FA27A52AFEE0AF`.
TradeFinder and English translations changed after the original verification;
the original JAR is unavailable for byte comparison. That later 1.0.8 artifact
was preserved. Fresh verification and packaging use 1.0.9 to avoid assigning
the old checksum or old evidence to revised source.

## CEconomy 1.0.8 matching API and wallet/catalog fixes (2026-10-11)

Command: `test runGameTestServer runTradeGameTestServer jar --offline`, via the
GradleWrapperMain invocation documented below. Final log:
`build/review/matching-release.log`.

- 46 JUnit tests passed: the existing 36 plus six catalog/withdrawal/precision
  regressions and four generic provider/reload/defensive-copy/quote-codec tests.
- 43 baseline/regression GameTests passed, including wallet withdrawal reordering,
  stale prices, output removal, invalid quantities, overflow, datapack event sync,
  ten generic matching transaction tests, and concurrent Trade Finder regressions.
- All four standalone trade GameTests passed, retaining normal purchases/sales,
  wallet/stock/payment assertions, reload failure recovery and operator restrictions.
- Generic matching tests cover real custom-name/custom-data component variants,
  mixed sales, exact consumption/payment, native stock/binding persistence,
  explicit partial policy/offhand inclusion, finite/admin stock behavior,
  full wallets/stock, insufficient funds, duplicate/invalid provider plans,
  provider absence/conflicts/reloads/failures, changed components/configuration,
  stock/bank/wallet/security changes, expiration, overflow, accurate client offer
  payloads, forged IDs and replay rejection.

Final release: `build/libs/ceconomy-1.0.8.jar`.
SHA-256: `EF81DAC8811C453132DEC578ACDBF8D9F152AA2783DD9DAED428BFD7E8926C21`.
Minecraft 1.21.1, NeoForge >=21.1.257; payload protocol `ceconomy:main:4` requires
matching client/server updates. Minimum addon matching API version is CEconomy 1.0.8.

The preceding fixes-only `ceconomy-1.0.7.jar` remains in build/libs; the combined
release is 1.0.8. No installed pack, synced Server Files LIVE, original world or
playerdata was modified. Generic providers are test/example implementations only.
CalemiCrime's provider, real component schema and cross-mod multiplayer behavior
were not loaded or tested. They require separate integration verification.
Client quote rendering was source-checked, not visually verified in a live client.

Verified on 2026-10-04 against Minecraft 1.21.1 and NeoForge 21.1.253.

* 17 JUnit tests passed: parsing and validation, all retained conversion fixtures,
  addon registration/unavailable adapters, modern syntax, FileKey persistence,
  dynamic prices and recovery progress, removed trades, asynchronous download/
  validation/cache-write failure recovery.
* 13 existing GameTests passed with Minecraft, NeoForge and CEconomy alone.
* 4 standalone trade GameTests passed: disabled/blank remote defaults, no optional
  mods present, real vanilla purchases and sales with wallet balance/stock/price
  assertions, native persistence/unloaded posts/deleted keys, operator access and
  actual manager reload/validation failure retaining the cache.
* 6 optional integration GameTests passed. Ninety legacy payloads round-tripped
  through installed codecs, including 31 Etched albums and 28 Hostile Networks
  models. The other six server-specific loot-box payloads remain test-only adapter
  conversion checks because the installed CalemiCrime jar is incompatible with
  the renamed mod ID.

The baseline bank-placement test now supplies absolute block positions. The check
menu test directly verifies menu validity after its check leaves the hand, avoiding
a mock login's unnegotiated network connection. These are test-harness corrections;
no gameplay packet restriction was weakened.

The release archive was inspected: mod ID `ceconomy`, name CEconomy, version 1.0.2,
NeoForge minimum 21.1.253; FTB/Curios metadata explicitly optional. Fixture snapshots,
integration tests, test templates, server-specific adapters and vendor jars are
excluded. Compiled release classes contain no owned spreadsheet ID, machine path,
server trade key or CalemiCrime reference. Google source fields default blank;
remote loading and startup downloading default false.

Standalone startup was verified using isolated GameTest servers, not the original
world or a complete production pack. Production client multiplayer connections and
live private Google access were not exercised. Public CSV access was read
successfully for fixture capture. Optional adapters target the documented
installed component layouts; unrelated mod data requires a separate addon or modern
components.

## Service-account authentication (2026-10-05)

The release now bundles Google Auth Library for Java 1.50.0 and its transitive
dependencies in a privately relocated nested JAR. Minecraft's pinned libraries
remain separate. `tradeSheetCredentialsFile` defaults blank; sheet ID/tab/CSV URL
remain blank and remote/API/startup loading remain disabled.

The authentication tests exercise generated test-only RSA credentials with the
real ServiceAccountCredentials loader and a mocked HTTP token endpoint: signed
requests contain only spreadsheets.readonly, a rejected exchange is redacted,
retry succeeds, an expired token refreshes and a valid token is reused. They also
cover missing/malformed/wrong-type files, credential path changes, external-token
fallback, invalid token header redaction and authentication failure preserving
active definitions and the last-valid cache. No live credentials are required.

Run `build runTradeGameTestServer` for the unit suite, release JAR and isolated
standalone trade tests. Server setup and rotation instructions are in TRADES.md.
The final run passed all 25 JUnit tests (including eight authentication tests) and
all four standalone trade GameTests. The release archive contains the isolated
authentication library and excludes authentication tests and generated credentials.
Live Google sharing/permission checks remain dependent on the operator's account
and server setup. Installed packs and original worlds were not touched.

Build with `build`; run baseline tests with `runGameTestServer` and standalone
trade tests with `runTradeGameTestServer`. Pass
`-PtradeVerificationMods=<optional-test-mod-directory>` for vendor verification.
The Windows wrapper batch file mishandles an ampersand in this checkout's parent
path; invoking GradleWrapperMain directly works. Local verification logs are in
the ignored logs directory, with JUnit results under build/test-results/test.

The CalemiCrime dependency on `ceconomynextgen` is a separate pack compatibility
issue. No CalemiCrime dependency, installed jar or original 1.18.2 world was changed.

## CEconomy 1.0.3 gameplay/resource fixes (2026-10-06)

The existing rename, trade loading and Google authentication changes were retained.
The release version was advanced to 1.0.3 to preserve the existing 1.0.2 archive.

Final command: `build runGameTestServer runTradeGameTestServer --offline`, invoked
through `java -Dgradle.user.home=%USERPROFILE%/.gradle -cp
gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain` to avoid
the known Windows batch-wrapper ampersand issue.

- All 25 JUnit tests passed (14 loading, 8 authentication, 3 reload).
- All 20 baseline/regression GameTests passed: the existing 13 plus seven new
  test-only economy regression tests.
- All four standalone trade integration GameTests passed.
- Native resource validation found all 13 mod recipes and their advancements,
  nonempty declared ingredients (excluding intentional blank crafting cells),
  the correct bank result item, mining and wallet tags, and the loaded biome
  modifier with raritanium actually added to the plains generation settings.
- Native loot checks verified plain versus Silk Touch ore drops and the bank
  item. Stock-removal tests checked component preservation, first and last inventory slots,
  separate block loot, no same-block drops, and no duplicate stale callbacks.
- Explosion tests forced both blocks into the affected-block list and verified
  unchanged block entities, bank funds, stock and absence of drops.
- Purchase tests filled all 36 main slots, left equipment slots empty, and checked
  that an oversized purchase changed neither wallet, bank nor stock. A subsequent
  successful purchase delivered the correct items and transferred the exact funds.
- Break/security tests exercised the registered event listener, zero/nonzero bank
  balances, external region denial, member/officer/ally actions, unowned fallback,
  revoked menus, ordinary trade denial, creative-region denial and failed providers.
- Source datapack JSON parsed successfully and `git diff --check` passed.

Final archive: `build/libs/ceconomy-1.0.3.jar` (6,310,950 bytes).

SHA-256: `DDFBE9148F28660C3653466BA12C983C2B21176E7700AA521337DE053271F9B4`.

The archive was inspected for version 1.0.3, corrected datapack directories,
bank loot, NeoForge biome modifier, public security API and the nested Google
authentication library. Old plural datapack paths, the new regression class,
trade integration classes, fixture adapters, sheet fixture and test template are
absent. Expected error logs come from deliberately rejected trade reloads and
the test provider throwing to verify denied access; all assertions passed.

The CPlots adapter contract and required package/role updates are documented in
SECURITY_API.md. Validation used a test-only provider; an actual CPlots installation
and multiplayer client were not exercised. Neither CPlots nor BlockMigrator was
edited, and no release was installed into a live server or client.

## CEconomy 1.0.4 eight-bug fixes (2026-10-07)

Run `test runGameTestServer runTradeGameTestServer build --offline` using the
GradleWrapperMain invocation described above. Nine additional GameTests cover:
actual canceled/successful bank breaks; full, partial and successful Ender Bank
transfers in both directions and invalid requests; powered/unpowered gate reload;
registered login catalog synchronization; disabled local security with external
denial; fixed/linked/dynamic advertised prices; other-wallet transfers and open
wallet movement protection; empty catalog selection/client slot synchronization;
and cleared ownership/native removal state. Existing purchase, explosion, stock,
rename, trade-loading and authentication regressions are retained.

Actual CPlots verification is opt-in and isolated:
`runCplotsGameTestServer --offline -Pneo_version=21.1.255
"-PcplotsVerificationJar=../CPlots 1.21.1/build/libs/cplots-1.0.5.jar"`. It loads current CPlots/FTB dependencies in
`run-cplots-economy-tests`, saves only its generated fixture region, and verifies
vacancy, member/owner/ally access, external denial with local security disabled,
termination, native reload and subsequent tenant inheritance. The release remains
compatible with NeoForge 21.1.253; this optional check uses 255 because CPlots
requires it. CPlots and test fixtures are excluded from the release archive.

Wallet transfer behavior: depositing another wallet moves only currency that fits
into the open wallet. The source wallet item remains in the deposit slot even when
empty, with excess currency intact; removing/closing returns that item. The open
wallet cannot be deposited into itself, shifted or swapped while its menu is open.
Wallets are never persisted inside wallets. Conversion runs only on the server;
normal slot and wallet synchronization supplies client balances.

Public APIs remain compatible. Additive methods are TradingPostBlockEntity's
`getBroadcastMessage`, ValuableItemHelper's `walletOutputStack`, WalletScreenHandler's
`walletSlot`, and a ValuableItemSlot constructor overload controlling conversion.
`transferOrFillCurrency` remains void and now clamps to accepted destination capacity.
Wallet menu opening data adds its source slot; currency/check components now have
network codecs. The payload protocol is `ceconomy:main:2`, requiring updated clients
and servers together. Existing payload bodies and persisted component IDs are unchanged.

Logs: `build/review/fix-tests.log`, `build/review/cplots-fix-tests.log` and
`build/review/release-tests.log`. Multiplayer/client rendering and live Google
account permissions were not exercised. No original world, installed pack or
playerdata was modified, and unrelated migration blockers were not prerequisites.

Final required run passed 25 JUnit tests, 29 baseline/regression GameTests and
four standalone trade GameTests. The isolated actual CPlots run passed its native
tenancy/access/persistence test.

Final release archive: `build/libs/ceconomy-1.0.4.jar` (6311561 bytes).
SHA-256: `A4F067114DB33CAA165FAAD9F6BEA6390E14499E68A9FED020F6A526147F9DD3`. Metadata retains NeoForge >=21.1.253 and optional
FTB/Curios integrations. Only the existing Google authentication library is nested;
new regression/integration fixtures, CPlots and CalemiCrime are absent.

## CEconomy 1.0.5 tooltip fixes (2026-10-07)

Command: `java -Dgradle.user.home=%USERPROFILE%/.gradle -cp
gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain test build
--offline`. The final run passed all 33 JUnit tests: the existing 25 trade/loading,
authentication and reload tests plus eight tooltip regression tests.

Wallet withdrawal help lists click x1, Shift x16, Ctrl x64 and Ctrl+Shift x576.
The tooltip supplier runs on every final render pass, so modifier changes update
the selected item quantity and full currency cost without moving the pointer.
Selector help names the selected item, its full unit value and scrolling behavior;
empty catalogs produce explanatory text. A cost beyond the server's long currency
range produces an unavailable-cost explanation without altering transaction logic.

Bank and Ender Bank share the same final tooltip pass. Deposit/withdraw help
explains transfer direction, requested amount, source/destination limits and the
wallet-slot requirement. Button clicks send the selected amount unchanged by
Shift or Ctrl. Normal scrolling over the amount increases/decreases it by the
current step. Shift+scroll changes only the step by x10 or /10 within its limits;
Ctrl has no additional effect, and Ctrl+Shift follows Shift behavior. Server packet
handlers and transfer/rollback/security code are untouched.

The targeted screens no longer draw currency/amount/button tooltips inside
backgrounds, labels or widget rendering. They draw one custom tooltip, or the
normal container item tooltip, after the container render restores its pose.
The duplicate slot-tooltip loops and second amount renders were removed.
Hit tests use screen coordinates and half-open control bounds; wallet selection
uses the same rectangle for hovering and scrolling. Text wraps at 240 scaled
pixels (or the available screen width), preserves styles, and clamps tooltip
positions inside all screen edges.

Automated checks cover:
- All four wallet modifier combinations, selected quantity and full total cost.
- Supplier reevaluation while stationary, disabled controls, focus without hover,
  hidden controls and exact right/bottom hover boundaries.
- Empty catalogs and overflowing costs; selected item names and unit values.
- Selector scrolling in both directions, wraparound, single-item and empty lists.
- Bank amount/step scrolling, zero scroll and minimum/maximum limits.
- Tooltip positions at corners, edge midpoints and the center for window sizes
  640x480, 854x480, 1280x720, 1920x1080 and 2560x1440, at GUI scales 1 through 6
  wherever Minecraft's minimum 320x240 scaled viewport permits that scale.
- All added translated help text through Minecraft's Font splitter, using six-
  and nine-pixel synthetic glyph metrics and scaled widths 320, 427, 640 and 1280;
  checks assert line widths, preserved text and color styles.

These are JVM behavior/layout checks and source inspection, not GPU-rendered
screenshots or interactive client testing. Actual client rendering, font packs,
stationary physical modifier input and overlapping third-party overlays remain
unverified. No client/server/GameTest world was launched or modified for this
request. Nothing was deployed and the synced reference was not touched.

The final archive was compared entry by entry with 1.0.4. Only WalletScreen,
AbstractBankScreen, BankScreen, EnderBankScreen, CustomButton, ScrollableLongField,
the new ScreenTooltips class, en_us translations and version metadata differ.
Every other archive entry, including all server validation/security/transaction
classes and the nested authentication library, is byte-identical. Existing
CEconomyGameTests remain unchanged; new JUnit tests and integration fixtures are
absent from the release. Protocol remains ceconomy:main:2 and NeoForge minimum
remains 21.1.253. Whitespace checks passed with CRLF treated as line endings.

Release: `build/libs/ceconomy-1.0.5.jar` (6,312,733 bytes).
SHA-256: `098FECA31A3496E52AD3A64CE1CC9990B35A4EA01952F518D1857F8448CBC93D`.
## CEconomy 1.0.6 compact Alt tooltips (2026-10-07)

Final command: `java -Dgradle.user.home=%USERPROFILE%/.gradle -cp
gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain test build
--offline`. All 36 JUnit tests passed: 25 existing trade/authentication/reload tests
and 11 tooltip tests. No game world or installed client/server was launched.

Default wallet withdrawal now shows `Withdraw x[quantity] — [total cost]` and a
muted `Hold Alt for info` hint. Alt replaces the hint with one compact modifier
instruction. The coin selector shows the item name and value; Alt reveals only
`Scroll to change denomination.` Bank/Ender Bank actions show the selected amount;
Alt reveals transfer direction and `Scroll over the amount to adjust.` The amount
control shows its current value; Alt adds amount scrolling, Shift step scrolling
and the current step. Missing-wallet, empty-catalog and overflow explanations stay
visible with or without Alt. Normal text uses the default color, details/reasons
gray, and hints dark gray; no colored headings or capacity explanations remain.

Alt is read only by presentation suppliers in the final screen pass, every frame.
It is absent from click/scroll transaction logic. Shift/Ctrl quantities, amount
scrolling, packet payloads, security, validation and rollback are unchanged.
Tooltip wrapping is capped at 220 scaled pixels or available screen width; final
render order, screen coordinates, edge clamping and single-tooltip selection remain.

Tests cover normal/Alt views, all four wallet modifier combinations and cost,
stationary supplier updates through repeated Alt press/release, hidden/focused/
disabled buttons, missing wallets for both bank actions, empty catalogs, overflow,
selector cycling, and bank amount/step limits. Complete translated normal/Alt
views (including unavailable states and every multiplier) are wrapped and positioned
at screen edges and centers for 640x480, 854x480, 1280x720, 1920x1080 and 2560x1440
windows at supported GUI scales 1–6. The six-pixel synthetic-font layout check keeps
normal views within three rendered lines and Alt views within six. Translation
wrapping/style tests also use nine-pixel synthetic glyphs and widths 320, 427, 640
and 1280. All referenced tooltip keys resolve; CRLF-aware diff checks pass.

These are automated JVM behavior/layout checks and source inspection. Physical
Alt input, GPU-rendered screenshots and live-client visuals remain unverified.
No worlds, synced reference or deployed installation were modified.

An entry-by-entry comparison against 1.0.5 found changes only in WalletScreen,
AbstractBankScreen, ScreenTooltips, en_us translations and version metadata.
All remaining entries, including bank subclasses, amount scrolling, packets,
transaction/security/validation classes and nested dependencies, are byte-identical.
New JUnit tests are excluded. Protocol remains ceconomy:main:2.

Release: `build/libs/ceconomy-1.0.6.jar` (6,313,019 bytes).
SHA-256: `64495F33BC1793FDEF1B8C0944642C7EBED7C3A62855AD40477DA42D64F5E76F`.

## CEconomy 1.0.16 pricing, inventory totals and discovery throttling (2026-10-17)

Final command (Java 21, offline):

```powershell
java -Dgradle.user.home=%USERPROFILE%/.gradle -cp gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain test check jar runGameTestServer runTradeGameTestServer --offline --console=plain
```

Passed all 52 JUnit tests, 56 baseline/matching gameplay tests and seven standalone
trade gameplay tests. Output is retained in `build/review/final-tests.log` and JUnit
reports in `build/reports/tests/test`. The gameplay tasks use their dedicated test
worlds. Gradle and existing event-subscriber deprecation warnings remain.

Inventory regressions cover one/stack/all gestures, exact variant stock and bank
debits, admin discard behavior, single-use tokens, forged/stale/expired tokens,
provider reloads, aggregate overflow and smaller sales after an unavailable total.
Dynamic regressions confirm the 64-item cumulative payout is 4,384 rather than
6,400, combined selections use cumulative pricing, successful sales advance price,
fractional price changes invalidate old valuations, and partial dynamic sets reject.
Dynamic multi-item sets retain the existing set-size button.

Display tests cover overflowing values, exact long limits, empty inventories,
defensive snapshots and server-provided combined totals. Live-registry packet
round trips preserve both available and unavailable combined values. The client
renders an unavailable value without summing potentially overflowing row totals.
Interactive GPU rendering and actual addon integrations were not exercised.

Throttle tests cover changing queries, filters and pages, duplicate refreshes,
continuous-request delivery and cancellation. The gameplay regression uses the
actual command, packet and server-tick handlers to verify coalescing, repeated-open
limits, session rotation and close cancellation. A player can receive at most one
finder response every three server ticks; the newest pending navigation is retained.

The workspace shared-output build convention stages the checked release at
`../LATEST BUILT JARS/.staging/ceconomy/jar/ceconomy-1.0.16.jar` (6,424,008 bytes).
SHA-256: `CA35F20F901176313AD28773BFFE98666C5CB125FA21EBEFAA80FD1A11B3F810`.
Archive metadata confirms version 1.0.16 and NeoForge >=21.1.262. New regression
classes and review probes are absent; the existing Google auth library remains
nested. Payload protocol is `ceconomy:main:8`, requiring matching client/server
updates. The staged JAR was not published or installed.

## CEconomy 1.0.17 interactive GUI checks (2026-10-17)

Real integrated-client checks exercised inventory gestures, cumulative dynamic
prices, overflow displays/rejections, set controls and Trade Finder navigation.
Fixed overlapping loading text, unbounded rejection tooltips and misleading
click-to-sell hints. All 53 JUnit and 63 gameplay tests passed afterward.
See [the GUI verification report](gui/GUI_VERIFICATION_1.0.17.md) for actions,
screenshots, server audits, the native GLFW restart/retry note and release hash.

## CEconomy 1.0.18 GLFW investigation and matching background (2026-10-17)

Reproduced the bundled GLFW access violation with an invalid active-window
property, repaired the native ownership check for the isolated Windows GUI test
launcher, and verified 1,000 event-poll/timed-wait pairs. Matching mode now hides
the recessed control outlines baked into the bulk-screen texture as well as the
widgets. All 53 JUnit and 63 gameplay tests passed; real client sale gestures,
overflow, set controls, Finder and GUI scales were exercised again.
See [the crash investigation and GUI report](gui/GLFW_CRASH_1.0.18.md) for native
scope, reproduction evidence, live audits and the staged release hash.

## CEconomy 1.0.19 automatic normal-client GLFW protection (2026-10-17)

The release now bundles a Windows x64 helper installed during client-only mod
construction. It checks ownership in the existing GLFW module's active-window
lookup, requiring no launcher flags or replacement native. Native regressions
cover owned-window focus, repeated installation, invalid same-process properties
and 1,000 cross-process poll/wait pairs with attached input queues.

All 53 JUnit and 63 gameplay tests passed. Both the standard development client
and the actual staged JAR in a separate mods directory loaded stock GLFW,
installed the guard and exited cleanly. The packaged run used no GUI fixtures or
development mod folders. See [normal-client verification](gui/GLFW_CLIENT_1.0.19.md)
for runtime details, logs, screenshots and the release hash.


## CEconomy 1.0.22 wallet preservation, atomic trades and bounded Finder pages (2026-10-20)

Validation commands (Java 21, cached dependencies):

```powershell
java -cp gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain test check runGameTestServer runTradeGameTestServer --offline --console=plain
java -cp gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain jar --offline --console=plain
```

All 59 JUnit tests, 66 core gameplay tests and seven standalone trade gameplay
tests passed. Logs are `build/review/final-fixes-tests.log` and
`build/review/final-fixes-jar.log`; JUnit reports are under
`build/reports/tests/test`. Gameplay used the dedicated existing test worlds.

New regressions cover over-capacity wallet reads and partial withdrawals,
rejection of payment-wallet sales, successful spare-wallet sales and purchases,
free finite trades without a bank, integer set pricing with fractional unit
values, injected stock-write failures, silent currency-write failures, exceptions
after bank debit, exact restoration of absent wallet components and balances above
capacity, unchanged dynamic prices after rollback, and post-commit listener errors.
Injected failures intentionally produce rollback/notification error logs.

Finder checks cover 10,000 locations without omissions/duplicates, bounded item
and location pages, clamping after removal and extreme page requests, stale
navigation replies, request codec round trips, shared throttling/cancellation,
and a live-registry response round trip preserving the full 420-location count
while transmitting only the final three entries. The existing server command,
packet and tick-handler throttle regression also passed. Client rendering was
compiled and stale-response decisions were unit-tested; an interactive GUI
session and optional CPlots/vendor integrations were not rerun.

Release version is 1.0.22 and payload protocol is `ceconomy:main:9`; update
clients and servers together. The archive includes the shared transaction
implementation and excludes new regression classes and interactive/audit fixtures.
The checked JAR is staged, not published or installed:
`../LATEST BUILT JARS/.staging/ceconomy/jar/ceconomy-1.0.22.jar`.

Size: 6,488,629 bytes. SHA-256: `B214F072FFCB45BCAF24635B879D8D1CF37CF9C4EF2A3307AD75F7B493FC0A7E`.


## CEconomy 1.0.22 interactive follow-up (2026-10-20)

Live client checks passed for server-paged Finder locations, reverse/rapid
navigation, filtering/search, coordinate copying, item pages, resize and GUI
scales 1–4. Wallet checks confirmed preservation above reduced capacity,
withdrawals, blocked/accepted deposits, active-wallet sale rejection, spare-wallet
sale and purchase with exact server balances/stock. No production issue was found.
The reusable opt-in fixture gained wallet modes and detailed audit output.

Both gameplay suites ran again successfully (66 core and seven standalone tests);
59 unchanged JUnit tests remain passing. The staged release hash is unchanged.
See [the interactive verification report](gui/GUI_VERIFICATION_1.0.22.md) for
screenshots, audit results, commands, logs and scope.


## CEconomy 1.0.23 release build (2026-10-20)

Bumped version metadata and installation documentation to 1.0.23.
`java -cp gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain build --offline --console=plain`
completed successfully and copied the checked release to
`../LATEST BUILT JARS/ceconomy-1.0.23.jar`. Build log:
`build/review/release-1.0.23-build.log`.

Archive verification confirms version 1.0.23, mod ID `ceconomy`, unchanged payload
protocol `ceconomy:main:9`, both transaction implementations, exclusion of the
interactive/audit/regression fixtures, and exact agreement between staged and
published bytes. The production code is unchanged from the 1.0.22 automated and
interactive verification above; this build passed its configured test/check tasks.

Size: 6,488,630 bytes. SHA-256: `A6DA00FDCBC9F0759C5F1E243B908694F83D09D82345724F75985233231C651E`.
