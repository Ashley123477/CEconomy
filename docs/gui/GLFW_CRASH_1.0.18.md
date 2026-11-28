# GLFW crash investigation and CEconomy 1.0.18 GUI verification

2026-10-17; Windows 11 x64, Java 21, Minecraft 1.21.1, NeoForge 21.1.262.

The launcher-only scope described below is historical. Version 1.0.19 adds
[automatic protection to normal clients](GLFW_CLIENT_1.0.19.md).

## Cause and scope

The original report, `build/interactive-gui-run/hs_err_pid61400.log`, records an
access violation in `glfw.dll+0x101ab` from `RenderSystem.limitDisplayFPS`.
The failing instruction compares a byte at `RDI + RBP + 0x90`, with
`RBP = 0x154` (GLFW's left Shift key). The reported invalid address equals that
sum. This identifies the modifier-key repair loop in
[`_glfwPollEventsWin32`](https://github.com/glfw/glfw/blob/3.4/src/win32_window.c).
That loop obtains the active HWND, reads its `GLFW` property, and treats the value
as a pointer to a local GLFW window without checking ownership.

Windows input queues can share focus when attached; see Microsoft's
[`AttachThreadInput` documentation](https://learn.microsoft.com/en-us/windows/win32/api/winuser/nf-winuser-attachthreadinput).
Another GLFW process's window then exposes a pointer that is invalid in the
calling process. Multiple Minecraft windows and focus automation were present
around the original crash. That is the likely trigger; the crash report alone
does not identify which action attached the threads.

The repair resolves the active HWND against GLFW's own window list before
reading modifier state. It never dereferences an unowned window's property.
`tools/glfw/CMakeLists.txt` applies this small change to official GLFW 3.4 source,
with archive SHA-256
`a133ddc3d3c66143eba9035621db8e0bcf34dba1ee9514a9e23e96afd39fd57a`.

Only the opt-in Windows x64 `runInteractiveGuiClient` uses this native build via
`org.lwjgl.glfw.libname`. Normal Gradle builds, installed Minecraft clients and
the release mod's native dependencies are unchanged. A launcher using its stock
GLFW can still encounter the upstream defect under the same focus conditions.
This native fix is deliberately kept out of the CEconomy release archive.

## Native regression

`tools/glfw/active_window_regression.c` creates an owned GLFW window and a
non-GLFW test HWND with an invalid `GLFW` property. The latter models a foreign
window pointer without accessing any other application. Both poll and timed-wait
event paths are exercised 1,000 times, followed by destruction and termination.

| Runtime | Result |
| --- | --- |
| Exact bundled LWJGL 3.3.3+5 `glfw.dll` | Access violation, exit `-1073741819` (`0xC0000005`). |
| Guarded GLFW 3.4 | All 1,000 poll/wait pairs pass; clean shutdown, exit 0. |

Output: `build/review/glfw-native-regression.log`.
The GUI launcher runs the guarded regression before every launch and fails if it
does not pass. `verifyInteractiveGlfw` also runs it independently. A running Java
module inspection confirmed the real client loaded
`build/native-glfw/guarded/bin/glfw3.dll`, rather than the stock DLL.

## Matching-screen shadow

The bulk-trade texture contains recessed outlines for the quantity field, reset
control and Sell button. Matching mode hid the widgets but still drew those
outlines. `BulkTradeScreen.renderBg` now covers that area with a stretched clear
strip from the same texture before drawing the matching instructions. This
preserves the panel colour supplied by a resource pack. Normal set controls
continue using the original background.

## Interactive checks

The real integrated client used the repaired DLL at 1280x900. The first session
completed in 5m 21s and exited normally. Its log is
`build/review/gui-native-fixed.log`; the restart log is
`build/review/gui-native-restart.log`.

| Check | Observed result |
| --- | --- |
| Matching one and Shift stack | Two sales paid 50 RC, leaving one Alpha item. |
| Matching restart and all | Fresh client launched from the configuration cache, passed native verification, survived explicit activation, and sold two Alpha plus three Beta for 70 RC. Both client sessions shut down cleanly. |
| Overflow all | Rejection remained bounded inside the window; all 1,088 items and zero wallet balance remained. |
| Overflow smaller sale | One item paid exactly 9,000,000,000,000,000 RC; 1,087 items remained. |
| Two dynamic sets | Eight items paid 199 RC; next two-set price was 195 RC. Quantity, reset and Sell widgets remained visible. |
| Dynamic one, stack and all | All 128 items sold for a combined 5,078 RC; server audit confirmed the balance and empty eligible slots. |
| Finder | Diamond search, Buying filter, three expanded locations and copying coordinates worked. Search and filter survived GUI scales 1, 2 and 3. |
| Matching background scales | No quantity/reset/Sell recesses at scales 1, 2 and 3; instructions and inventory stayed visible. |

Screenshots from this pass include `2026-10-17_11.44.06.png` (matching),
`2026-10-17_11.45.56.png` (set controls), `2026-10-17_11.47.08.png` (Finder)
and `2026-10-17_11.47.37.png` (dynamic sale completion), in
`build/interactive-gui-run/screenshots`.
The restart's `2026-10-17_11.49.11.png` shows the clean matching background before
selling; `2026-10-17_11.49.36.png` shows all matching items sold. No new JVM fatal
error report was produced during either repaired-client session.

## Automated checks

`test check jar runGameTestServer runTradeGameTestServer --offline --console=plain`
passed: 53 JUnit tests and 63 gameplay tests (56 baseline/matching, seven trades).
Log: `build/review/gui-1.0.18-final-tests.log`.

Staged JAR: `../LATEST BUILT JARS/.staging/ceconomy/jar/ceconomy-1.0.18.jar`,
6,423,996 bytes; SHA-256
`C20A81467840644C8AB88AF3F416A7027790A616C8ED5082D252EFD343DFB211`.
Protocol remains `ceconomy:main:8`. The JAR was staged, not published or installed.
