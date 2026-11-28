# CEconomy / CPlots security integration

CEconomy 1.21.1 exposes the optional Java API in `com.ashley.ceconomy.api.security`.
There is no CPlots or CalemiCrime runtime dependency. CPlots owns region lookup,
active tenancy, team roles, alliances, rental expiry and region protection.
This change does not modify CPlots or BlockMigrator.

## Required CPlots adapter behavior

Register one `ExternalSecurityProvider` through
`ExternalSecurityRegistry.register(ResourceLocation, provider)` during common
setup (enqueue setup work), only when CEconomy is present. Compile the adapter
against this release's API; the old `com.ashley.ceconomynextgen` package is gone.
Keep the optional adapter class isolated so it is never loaded without CEconomy.

`checkAccess(Player, Level, BlockPos, ISecuredBlock, SecurityAction)` receives the
actual server block position. Resolve its current region and tenant on every call.

| Actor within an active tenant region | USE | CONFIGURE | BREAK |
| --- | --- | --- | --- |
| Tenant owner | ALLOW | ALLOW | ALLOW |
| Tenant officer | ALLOW | ALLOW | ALLOW |
| Tenant member | ALLOW | DENY | DENY |
| Ally or nonmember | DENY | DENY | DENY |

Return `DENY` for disallowed operations in any region CPlots protects, including
unowned CEconomy blocks. Decide unrented regions, expired tenancies, region-owner
rights and `EXTEND_NETWORK` using CPlots' own rules. Return `PASS` only when
CPlots deliberately defers to CEconomy's local rules, such as outside its regions.
Do not return `PASS` for an ally or unauthorized member inside a protected region:
`PASS` invokes the local fallback.

`ALLOW` overrides the block's stored CEconomy owner. `DENY` overrides every other
provider's allow, the unowned-block fallback, and creative mode. A provider access
exception denies access. Local security configuration never disables external
region checks. A funded bank's break guard still applies after an external `ALLOW`.

CEconomy invokes `USE` for bank opening, bank packet validation, ordinary trades,
bulk-menu access and ongoing menu validity. It invokes `CONFIGURE` for editor
opening, editor packets and editor validity, and `BREAK` both at mining start and
the authoritative NeoForge `BlockEvent.BreakEvent`. It never uncancels another
mod's event. Region protections registered by CPlots continue to apply.

The bulk menu is available to members allowed to `USE`; its edit control is
available only when `CONFIGURE` is allowed. Revoke/expiry checks close menus on
the next validity check and reject subsequent packets/trades.

## Network domains and ownership

`getSecurityDomain(Level, BlockPos, ISecuredBlock)` may return an opaque stable
domain string such as a region/active-tenant identifier. Return the same domain
for CEconomy network blocks that CPlots allows to share funds. Different domains
cannot connect. If only one endpoint supplies a domain, it cannot connect to an
endpoint without that domain. Domains are namespaced by provider registration ID.
Choose whether multiple plots share a tenant domain within CPlots; CEconomy does
not infer that policy.

`ISecuredBlock.setSecurityOwner(UUID, String)` transfers persisted local ownership
and synchronizes it. Passing `null` clears ownership. Ownership migration is
optional: the provider's current tenant decisions remain authoritative even when
an old owner's UUID is still stored. CPlots/BlockMigrator must call this public API
if they need to change local fallback ownership rather than edit private fields.

Without an applicable provider, unowned banks/posts allow use, configuration and
breaking (a bank still needs a zero balance). Owned banks/posts allow local owner
administration and configured FTB teammate use; allies never gain local bank/post
access through `allySecurityAccess`. Creative access only applies after external
providers pass. Existing generic cable security behavior is retained.

## Block lifecycle

Player breaking a bank with any nonzero stored balance is canceled with
"Withdraw all funds from this bank before breaking it." Empty banks drop one
`ceconomy:bank_item`; existing item inventory drops separately. Administrative
world replacement is not a player break and does not go through this guard.
Both banks and trading posts ignore explosion removal, even when forced into an
explosion's affected-block list. Trading posts drop and clear their actual stock
once on server-side block replacement/removal, separately from their block item;
same-block state updates and unloading do not emit stock. Moving callbacks do
not emit stock.

## Validation boundary

The CEconomy regression server exercises the adapter contract with a test-only
provider: member use, officer administration, ally denial, unowned-region denial,
creative-region denial, permission revocation and provider failure. This validates
CEconomy's API behavior, not a deployed CPlots adapter. CPlots must register/adapt
its provider to this package and implement the role table above; live tenant and
region decisions need validation in that project's own integration tests.

## 1.0.4 persistence and administration

Disabling CEconomy's local security allows local use and administration, including
configuration and breaking. External providers are still consulted first and
may deny any of these actions. The funded-bank break restriction remains active.
Native bank/post saves remove cleared owner fields, and banks now report the
standard BlockEntity removal state. The existing public security API is unchanged.

An isolated test using CPlots 1.0.5 and NeoForge 21.1.255 verifies its actual provider:
current tenant members can use banks/posts, ordinary members cannot administer,
owners can administer, and allies are denied. Initial vacancy preserves stored
ownership; actual tenancy termination clears ownership across native save/reload;
a subsequent tenant inherits existing funds and stock. No live world was used.
