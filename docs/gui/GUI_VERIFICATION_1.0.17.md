# CEconomy 1.0.17 interactive GUI verification

Date: 2026-10-17. Minecraft 1.21.1, NeoForge 21.1.262, Java 21.

Testing used a real GPU-rendered development client and its integrated server at
1280x900 in `build/interactive-gui-run`. The disposable world and fixture inventory
are separate from installed clients, servers and original worlds. The test client
was closed cleanly after the final pass.

| Check | Result |
| --- | --- |
| Matching click-one and Shift stack | One Alpha paid 20 RC; three Beta paid 30 RC. Server audit: 50 RC, one Alpha remaining. |
| Matching all variants | Ctrl+Shift sale consumed two Alpha and three Beta; server audit: 70 RC. |
| Dynamic one/stack/all | One item paid 100 RC, the remaining 63-item stack paid 4,284 RC, and the last 64 paid 694 RC. Server audit: 5,078 RC with no eligible items left. |
| Overflow | 1,088 eligible items displayed `Unavailable` without crashing. Sell-all rejected with unchanged eligible inventory and a zero wallet; a separate smaller-sale check paid exactly 9,000,000,000,000,000 RC. |
| Multi-item dynamic sets | Scrolling from one to two four-item sets showed eight items for 199 RC. Clicking Sell removed eight items; server audit: 199 RC, next two-set price 195 RC. |
| Discovery | Search and Buying filter produced three diamond locations; expanding, paging locations, copying coordinates, item pages 1–3, wheel bounds, empty search results and Escape close worked. |
| GUI scale | Finder retained search/filter state at scales 1 and 2; the main buyer and final error checks used the automatic scale of 3. |

Native mouse input tested click-one, controls, search, filters and navigation.
The fixture's F6 shortcut forwards a real screen click at the pointer while the
physical Shift or Ctrl+Shift keyboard chord is held. These gestures use the normal
screen handlers, payloads, server transactions and acknowledgments.

## Issues found and fixed

- The loading caption `Checking prices…` crossed into the Value label. It now reads
  `Checking…`, with a font-layout regression checking the reserved width.
- Long rejection messages could extend outside the window. Bulk-screen errors and
  inventory tooltips now use wrapped, bounded placement in one final render pass.
  The final live pass showed the complete rejected-sale message inside the window.
- Set-only buyers displayed `Click to sell` despite having no inventory-click
  offers. The hint now requires eligible server-provided rows. This was verified
  again on the rendered set-only screen and after selling all matching items.

One intermediate restart crashed in native `glfw.dll` during
`RenderSystem.limitDisplayFPS`, outside CEconomy Java code. The retained report is
`build/interactive-gui-run/hs_err_pid61400.log`. A fresh launch completed the final
GUI checks and clean shutdown without recurrence.

## Evidence and reproducibility

Use `runInteractiveGuiClient` for the reusable, opt-in fixture described in the
README. Fixtures are in `src/tradeIntegration` and excluded from release archives.

- First-pass interactions and audits: `build/review/interactive-gui.log`.
- Final live interactions and clean exit: `build/review/interactive-gui-retry.log`.
- Matching-all screenshot: `build/interactive-gui-run/screenshots/2026-10-17_11.29.05.png`.
- Overflow screenshot: `build/interactive-gui-run/screenshots/2026-10-17_11.29.44.png`.
- Corrected set-only screen: `build/interactive-gui-run/screenshots/2026-10-17_11.30.43.png`.
- Finder empty results: `build/interactive-gui-run/screenshots/2026-10-17_11.31.23.png`.

Final automated command:

```powershell
java -Dgradle.user.home=%USERPROFILE%/.gradle -cp gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain test check jar runGameTestServer runTradeGameTestServer --offline --console=plain
```

All 53 JUnit tests and 63 gameplay tests passed (56 baseline/matching, seven
standalone trades). Log: `build/review/gui-final-tests.log`.

Staged release: `../LATEST BUILT JARS/.staging/ceconomy/jar/ceconomy-1.0.17.jar`,
6,423,836 bytes. SHA-256:
`F19A5EA02B05777870BE1BD4CCDD1258F9386436B2F0B9F514042E863289B6B9`.
Archive checks confirm 1.0.17 metadata, the shortened caption and absence of GUI
fixtures, preview helpers and new tests. Protocol remains `ceconomy:main:8`.
The release was staged, not published or installed. Optional addon GUIs,
third-party font/resource packs and separate remote multiplayer clients were not tested.
