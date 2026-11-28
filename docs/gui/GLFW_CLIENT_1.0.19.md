# CEconomy 1.0.19: automatic GLFW protection in normal clients

2026-10-17; Windows 11 x64, Java 21, Minecraft 1.21.1, NeoForge 21.1.262.

## Runtime implementation

Normal Windows x64 clients now install the ownership guard automatically from
`CEconomyClient`'s client-only mod constructor. No JVM flags, replacement GLFW
library or native build tools are required by players. The release JAR includes
both `GlfwWindowGuard.class` and the 104,448-byte `ceconomy_glfw_guard.dll`.
Dedicated servers do not construct this client entry point; other operating
systems return before loading the Windows native.

The helper locates the already-loaded GLFW module using LWJGL's actual
`glfwPollEvents` address. It redirects that module's `GetActiveWindow` import to
an ownership check, rather than replacing GLFW or changing native instructions.
The import is found through the documented
[PE import address table](https://learn.microsoft.com/en-us/windows/win32/debug/pe-format).
The guard rejects handles from other processes using
[`GetWindowThreadProcessId`](https://learn.microsoft.com/en-us/windows/win32/api/winuser/nf-winuser-getwindowthreadprocessid),
and rejects other modules' window classes using the class procedure returned by
[`GetClassLongPtrW`](https://learn.microsoft.com/en-us/windows/win32/api/winuser/nf-winuser-getclasslongptrw).
This prevents GLFW from reading an alien window's pointer during modifier repair.
Owned GLFW windows continue reporting focus normally.

The import pointer is exchanged atomically and its original page protection is
restored. The helper remains loaded for the process lifetime. It changes only
the current process's GLFW import; installed native files and other processes
are untouched. The helper depends only on Windows' USER32 and KERNEL32 DLLs.

The Java loader extracts the bundled bytes to a SHA-256-named directory under
`.ceconomy/natives` in the game directory. Completed files are moved into place
before use, allowing concurrent clients to share the cache, and cached bytes
must match the resource before loading. Installation success or failure is
explicitly logged. Unsupported Windows architectures log that protection is
unavailable; this build supplies Windows x64 protection.

The earlier full GLFW source patch remains a native development reference. The
interactive GUI launcher now also uses stock GLFW plus this release guard.

## Regression checks

`verifyClientGlfwGuard` exercises the **bundled** helper against the stock
LWJGL 3.3.3 GLFW DLL extracted from its Maven artifact:

- Installing twice before GLFW initialization succeeds.
- An owned GLFW window still reports focus.
- A same-process non-GLFW window with an invalid `GLFW` property survives 1,000
  poll/timed-wait pairs.
- A separate child process supplies the active HWND through attached input
  queues. Another 1,000 poll/timed-wait pairs pass; the child exits cleanly.

The unprotected stock DLL's access violation was reproduced in the earlier
[native investigation](GLFW_CRASH_1.0.18.md). Logs for the release guard are
`build/review/glfw-1.0.19-cross-process.log` and
`build/review/gui-1.0.19-final.log`.

Native source is in `tools/glfw/client_guard.c`. Developers can rebuild the
bundled DLL with `updateBundledGlfwGuard`; this optional task requires CMake,
Visual Studio C++ tools and a JDK. Regular Java builds use the bundled binary.

## Real-client verification

Two separate clients used stock GLFW with no `org.lwjgl.glfw.libname` override:

| Run | Evidence |
| --- | --- |
| Standard `runClient` with disposable fixtures | Constructor logged guard installation into the normal LWJGL temporary `glfw.dll`. Click-one, Shift-stack and Ctrl+Shift sale gestures sold all matching items for 70 RC. Matching background remained clear. Clean shutdown, exit 0. |
| Actual staged release JAR in `build/release-client-run/mods` | Development mod folders were cleared, GUI fixture properties were absent, and no fixtures were packaged. The client loaded 1.0.19 from the JAR, installed the guard into stock GLFW, joined a copied world, opened the wallet showing 70 RC, and shut down cleanly with exit 0. |

The release smoke run removed the development classpath's duplicate auth library
because the release JAR supplies its nested copy. No release contents changed for
this test. Launch configuration is retained in `build/release-client.gradle`.

Logs: `build/review/gui-1.0.19-normal-client.log` and
`build/review/gui-1.0.19-release-client.log`. Screenshots:
`build/interactive-gui-run/screenshots/2026-10-17_11.58.16.png` and
`build/release-client-run/screenshots/2026-10-17_12.01.08.png`.
Loaded-module inspection confirmed stock `glfw.dll` plus the extracted helper.
The stock DLL still matches the original distribution bytes. No new JVM fatal
error report was produced in either client directory.

## Automated suite and release

`test check jar verifyClientGlfwGuard runGameTestServer runTradeGameTestServer`
passed offline: 53 JUnit tests, 56 baseline/matching gameplay tests, seven trade
gameplay tests and native checks. Log: `build/review/gui-1.0.19-tests.log`.
The final normal build configuration passed `test check jar verifyClientGlfwGuard`
again; its Java checks were up to date and the native regression ran again.

Published release: `../LATEST BUILT JARS/ceconomy-1.0.19.jar`,
6,480,207 bytes. SHA-256:
`A03C8300ECD99922CB98E618BA833C341FC64A93976C7836DE3AF7D67C895066`.
The published JAR is byte-identical to the smoke-tested JAR. Its embedded
helper matches the tested resource, SHA-256:
`523e01d032f1b95c05c7f3d0d5c17e3aa90b70b58d26b0bdbe7ab42719c3e773`.
The matching-screen shadow fix remains included. Protocol is `ceconomy:main:8`.
Published using `publishLatestJar` with a pre-publication hash guard, then verified
against the tested SHA-256. Log: `build/review/publish-1.0.19.log`. The workspace
release task removed previous CEconomy versions. Existing player profiles were
not modified.
