# CEconomy 1.0.22 interactive GUI verification

2026-10-20. Minecraft 1.21.1, NeoForge 21.1.262, Java 21, Windows x64.

A real development client and integrated server ran in the dedicated
`build/interactive-gui-run/New World` fixture environment. Native window input
clicked the ordinary screens. The existing F6 fixture shortcut forwarded actual
screen clicks with physical Ctrl+Shift held for bulk wallet withdrawals. F9
captured native Minecraft screenshots and printed server-owned inventory,
per-wallet balances, bank balance and stock; Finder audits also recorded the
received page metadata and positions.

## Results

| Check | Observed result |
| --- | --- |
| All Diamond locations | Eight locations displayed as 1–3, 4–6 and 7–8. Server response audits contained the corresponding x coordinates 3–5, 6–8 and 9–10, all at y=120, z=4. Counts remained eight; the last page had two entries and disabled Next. |
| Reverse/rapid location navigation | Wheel input returned from the final page to the first. Rapid double-click on Next advanced directly to the final page without an earlier reply replacing it. Further forward scrolling stayed at the final page. |
| Search and offer filters | Buying yielded three Diamond locations, all buying. Selling plus `diamond` search yielded five locations over two pages, all selling. Changing filters collapsed the old expanded list. |
| Location interaction | Clicking a location displayed `Location copied`. Escape collapsed the list, then closed Finder. |
| Item pages | Pages 1–3 covered thirteen items. Navigating items from an expanded list collapsed it. The final one-item page disabled Next. |
| Resize/scales | Checked native render sizes 1280x900 and 2560x1334, GUI scales 1–4. The selected filter and expanded location page survived scaling; labels, controls and tooltips remained usable. |
| Reduced wallet capacity | Prepared 2,500 RC, then reduced capacity to 1,000. Opening/rendering retained 2,500. One copper withdrawal left exactly 2,499 and increased the starting copper stack from ten to eleven. |
| Deposits/withdrawals above capacity | Depositing eleven coins while above capacity preserved the coins and 2,499 RC. Another one-coin withdrawal plus three Ctrl+Shift withdrawals of 576 each left 770. Replacing the eleven coins into the deposit slot then produced 781 RC. |
| Protected payment wallet | The ordinary Sell button rejected a buyer with only the active wallet. The wallet remained in slot 0 at zero RC; the bank remained at 10,000 and stock remained empty. |
| Spare wallet sale | Ordinary Sell consumed only the spare wallet, stocked it, credited the slot-0 wallet with 100 RC and debited the bank from 10,000 to 9,900. |
| New wallet purchase | Ordinary Buy delivered a zero-balance wallet into selected slot 0, debited the original funded wallet in slot 10 from 500 to 400 and credited the bank from 10,000 to 10,100. One of the two post wallets remained in stock. |

No additional production defect was found. The opt-in test fixture now includes
reusable wallet modes and detailed audits. Those fixture classes remain excluded
from the release. The temporary capacity override was restored to
9,000,000,000,000,000 when switching modes; the saved test configuration was
checked after clean shutdown. No installed client/server or original world was used.

The bundled GLFW guard regression passed before launch. The release guard
installed successfully in the live client. The client exited normally, saved all
world dimensions and completed Gradle successfully. The GUI log contains no ERROR
or exception entries.

## Evidence

- Live launch, audits and clean shutdown: `build/review/gui-1.0.22.log`.
- Finder [first page](1.0.22/finder-first.png), [last page](1.0.22/finder-last.png), and [resized last page](1.0.22/finder-resized.png).
- Wallet [preserved excess balance](1.0.22/wallet-preserved.png), [accepted deposit](1.0.22/wallet-deposit.png), [spare sale](1.0.22/wallet-sale.png), and [purchase](1.0.22/wallet-purchase.png).

Launch command:

```powershell
java -cp gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain runInteractiveGuiClient '-PinteractiveGuiWorld=New World' --offline --console=plain
```

Afterward, `test check runGameTestServer runTradeGameTestServer jar --offline`
succeeded: 59 JUnit tests have zero failures (unchanged unit tasks were up to
date), and both gameplay suites ran again, passing all 66 core tests and seven
standalone trade tests. Log: `build/review/gui-1.0.22-final-tests.log`.

The staged 1.0.22 release is byte-identical to the earlier tested JAR:
`../LATEST BUILT JARS/.staging/ceconomy/jar/ceconomy-1.0.22.jar`,
SHA-256 `B214F072FFCB45BCAF24635B879D8D1CF37CF9C4EF2A3307AD75F7B493FC0A7E`.
Protocol remains `ceconomy:main:9`. Nothing was published or installed.
