# Server-specific test fixtures

These snapshots came from the owned spreadsheet
`1CphZBKYhL3ZAJtwz3eIvnJjw_Hli8bpuEn1N1ikDvhI`, tab `all`, on 2026-10-04.
They contain 317 trade rows and 96 legacy item payloads. They are test inputs only,
not CEconomy defaults, installed definitions or a runtime download source.

FixtureTradeAdapters supplies the six CalemiCrime Pool conversions only for tests.
It demonstrates the public registration API and is excluded from the release jar.
The optional integration test input directory may contain the user's installed
vendor jars. No vendor jar is bundled, modified or required for standalone CEconomy.

The installed CalemiCrime 2.0.36 jar declares a dependency on `ceconomynextgen`.
That separate mod needs a dependency update before it can load alongside renamed
CEconomy (`ceconomy`). This task does not modify that dependency or jar. The fixture
tests preserve loot-box Pool data, but the six registered items cannot be exercised
with that incompatible jar. The original 1.18.2 world is never used by these tests.
