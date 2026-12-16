# Rules parity

Issue [#282](https://github.com/azimul-kabir/actua/issues/282) tracks a 1:1 parity pass on the
**Rules** engine against Actual Budget upstream, the same way
[docs/BUDGET_AUTOMATION_PARITY.md](BUDGET_AUTOMATION_PARITY.md) did for Budget Automation
(issue [#56](https://github.com/azimul-kabir/actua/issues/56)) and
[docs/SCHEDULED_TRANSACTIONS_PARITY.md](SCHEDULED_TRANSACTIONS_PARITY.md) did for Scheduled
Transactions (issue [#279](https://github.com/azimul-kabir/actua/issues/279)). Rules are central to
Actua: they drive transaction categorization, are shared by Scheduled Transactions (schedule-owned
condition extraction/merge, see `ScheduleConditions.kt`), and feed report filters
(`CoreReportEngine.kt`).

## Upstream references

The audited reference is Actual Budget
[v26.9.0](https://github.com/actualbudget/actual/tree/59fe126f637d858c061e1eeedbef5436c8f2225a)
(commit `59fe126f637d858c061e1eeedbef5436c8f2225a`), the same commit pinned by
`docs/ACTUAL_26_9_COMPATIBILITY.md` and `docs/SCHEDULED_TRANSACTIONS_PARITY.md`. The primary
implementation points are
[`packages/loot-core/src/shared/rules.ts`](https://github.com/actualbudget/actual/blob/59fe126f637d858c061e1eeedbef5436c8f2225a/packages/loot-core/src/shared/rules.ts)
(field/op tables, `getApproxNumberThreshold`), the `packages/loot-core/src/server/rules/` module —
[`condition.ts`](https://github.com/actualbudget/actual/blob/59fe126f637d858c061e1eeedbef5436c8f2225a/packages/loot-core/src/server/rules/condition.ts)
(condition evaluation),
[`action.ts`](https://github.com/actualbudget/actual/blob/59fe126f637d858c061e1eeedbef5436c8f2225a/packages/loot-core/src/server/rules/action.ts)
(action execution, including split/formula/handlebars actions),
[`rule.ts`](https://github.com/actualbudget/actual/blob/59fe126f637d858c061e1eeedbef5436c8f2225a/packages/loot-core/src/server/rules/rule.ts)
(`Rule`, `execActions`, split-transaction action orchestration), and
[`rule-utils.ts`](https://github.com/actualbudget/actual/blob/59fe126f637d858c061e1eeedbef5436c8f2225a/packages/loot-core/src/server/rules/rule-utils.ts)
(`rankRules`, `OP_SCORES`, `migrateIds`, `iterateIds`) — and
[`packages/loot-core/src/server/transactions/transaction-rules.ts`](https://github.com/actualbudget/actual/blob/59fe126f637d858c061e1eeedbef5436c8f2225a/packages/loot-core/src/server/transactions/transaction-rules.ts)
(`runRules`: the per-transaction orchestration that ties rule ranking, schedule bypass/exclusion,
category-group refresh, and payee-name resolution together). Actuali (MattFaz/actuali) commit
[`ce60837f`](https://github.com/MattFaz/actuali/commit/ce60837f1c672eb29e1e1a9a5f285c66fa282be5)
is the portable product/behavior reference per `AGENTS.md`; its
[`RulesEngine.swift`](https://github.com/MattFaz/actuali/blob/ce60837f1c672eb29e1e1a9a5f285c66fa282be5/Actuali/Actuali/Services/Rules/RulesEngine.swift)
is itself a client-side reimplementation of `condition.ts`/`action.ts` (a `TransactionBag` mirroring
a plain transaction row) and is the direct model Actua's `RulesEngine.kt` was ported from.

## v26.9.0 audit: operators, actions and invocation sites ([#669](https://github.com/azimul-kabir/actua/issues/669))

**Evidence.** [`tools/rules-fixture/generate.mjs`](tools/rules-fixture/README.md) runs 149 synthetic
transactions against 91 rules through Actual's own `runRules` (`rules-run`, `@actual-app/api` 26.9.0).
It writes `app/src/test/resources/rules-parity/upstream-26.9.0.json`, and `RulesParityFixtureTest`
replays every case through Actua's `RulesEngine`. The [`rules-parity`](../.github/workflows/rules-parity.yml)
workflow keeps the fixture current. Differences not listed with an issue in the test's `KNOWN_DIVERGENCES`
fail the JVM test run. "Fixture" names the cases; every condition case pairs a matching transaction with
a non-matching one, so each row is checked in both directions.

**Correction to the sections below.** When rules run on a transaction, Actual's `Condition.eval` reads the
raw field. So `contains`/`doesNotContain`/`matches` on id fields (`payee`, `category`, `category_group`,
`account`) test the **id**. The `category is/isNot (none)` transfer/parent expansion
(`conditionSpecialCases`) happens only in `conditionsToAQL`, which is used for queries and filters,
not rule runs. The behaviors described further down as rule-run behaviors are filter behaviors.

### Condition operators

| Field (type) | Operators | Actual | Actua | Status | Fixture |
| --- | --- | --- | --- | --- | --- |
| `imported_payee` (string) | is, isNot, contains, doesNotContain, oneOf, notOneOf, matches | case-insensitive; empty treated as `''`; `matches` lowercases the pattern; an invalid regex is false | `evaluateText` | Match | imported_payee … (10 cases) |
| `notes` (string) | is, isNot (incl. empty), contains, doesNotContain, hasTags, hasAnyTag | tag boundary regex `(?<!#)tag([\s#]\|$)` | `evaluateText`, `TagFilter` | Match | notes … (8 cases) |
| `payee`, `category`, `category_group`, `account` (id) | is, isNot, oneOf, notOneOf, is (none) | id comparison | `evaluateText` | Match | payee/category/category_group/account … |
| same | contains, doesNotContain, matches | tested against the **id** (lowercased id, value as written; no id matches nothing) | `evaluateIdText` during rule runs; report filters keep name matching, as `conditionsToAQL` does | Match ([#864](https://github.com/azimul-kabir/actua/issues/864)) | … contains/matches a name fragment |
| `category` | is (none) on a transfer | matches | matches during rule runs; report filters exclude transfers and split parents, as `conditionsToAQL` does | Match ([#865](https://github.com/azimul-kabir/actua/issues/865)) | category is empty on a transfer |
| `account` | onBudget, offBudget | `_account.offbudget` | `RuleContext.offBudgetAccountIds` | Match | account onBudget/offBudget |
| `amount` (number) | is, isapprox (`round(abs·0.075)`), isbetween (unordered), gt, gte, lt, lte; `inflow`/`outflow` options | | `evaluateNumber` | Match | amount … (12 cases) |
| `date` | is (day, month, year, recurring), isapprox (±2 days, recurring), isbetween (inclusive, two exact `YYYY-MM-DD` dates in either order; [#8878](https://github.com/actualbudget/actual/pull/8878)), gt, gte, lt, lte | | `RuleDateMatcher` | Match | date … (10 cases) |
| `cleared` (boolean) | is | | `evaluate` (boolean branch) | Match | cleared is true |
| `transfer`, `parent` (boolean) | is | never matches: rule runs have no such field | never matches during rule runs; report filters derive it from the payee/split | Match ([#865](https://github.com/azimul-kabir/actua/issues/865)) | transfer is true |
| `conditionsOp` | and, or | | `conditionsMatch` | Match | conditionsOp or |

### Actions

| Action | Actual | Actua | Status | Fixture |
| --- | --- | --- | --- | --- |
| `set` category, payee, notes, amount, date, cleared, account | [`action.ts`](https://github.com/actualbudget/actual/blob/59fe126f637d858c061e1eeedbef5436c8f2225a/packages/loot-core/src/server/rules/action.ts) | `Bag.set` | Match | set … |
| `set payee_name` (existing name, case-insensitive; or a new payee) | `payee = 'new'`, resolved after each rule | `pendingPayeeName`, resolved by the writer | Match | set payee_name … |
| `prepend-notes` / `append-notes` (incl. onto empty) | | | Match | prepend-notes, append-notes |
| `link-schedule` | sets `schedule` | | Match | link-schedule |
| `delete-transaction` | `tombstone = 1` | `isDeleted` → not inserted | Match | delete-transaction |
| `set` from a template / formula; `set-split-amount` and `splitIndex` | applied | applied; split rows use the atomic transaction writer | Match | set … from a template/formula, split by remainder |

### Ordering and orchestration

| Behavior | Actual | Actua | Status | Fixture |
| --- | --- | --- | --- | --- |
| Stage order pre → default → post | `rankRules` | `RuleRanker.rank` | Match | stage order |
| Ascending score within a stage | `OP_SCORES` | `RuleRanker.score` | Match | score order |
| Each rule sees earlier rules' changes | `runRules` applies rules in sequence ([`transaction-rules.ts#L367-L399`](https://github.com/actualbudget/actual/blob/59fe126f637d858c061e1eeedbef5436c8f2225a/packages/loot-core/src/server/transactions/transaction-rules.ts#L367-L399)) | `RulesEngine.apply` evaluates each rule against the values earlier rules set, including the category group, account and a payee name that matches an existing payee; the on/off-budget flag stays with the original account, as upstream's `_account` does | Match ([#863](https://github.com/azimul-kabir/actua/issues/863)) | a later rule sees an earlier rule's changes |
| Schedule-linked transaction: the schedule's rule skips its conditions; other schedules' rules don't run | `runRules` | `RulesEngine.apply` | Match | schedule-linked transaction … |
| Unlinked transaction matching a schedule's rule | rule applies normally | | Match | unlinked transaction matching a schedule rule |
| A user rule with a `link-schedule` action | runs with its conditions | treated as the schedule's own rule for that schedule's transactions (it identifies schedule rules by the action, not the schedules table) | Difference only when a non-schedule rule links a schedule; not separately filed | – |

### Where rules run

| Invocation site | Actual | Actua | Status |
| --- | --- | --- | --- |
| Manual entry (mobile editor) | `rules-run` while editing, `shouldApplyRuleChange` per field | `ActuaRepository.previewRules` while editing, `RuleChangeGuard`; `createTransaction` on save if not previewed | Match |
| Transfer's other leg | `runRules` for `notes`, `cleared`, `schedule` ([`transfer.ts#L71`](https://github.com/actualbudget/actual/blob/59fe126f637d858c061e1eeedbef5436c8f2225a/packages/loot-core/src/server/transactions/transfer.ts#L71)) | `ActualTransactionFormService` create/convert → `TransferLegRules.apply`: rules on the other leg without its category; keeps `notes`, `cleared`, `schedule`, and copies a linked schedule to the original leg | Match ([#852](https://github.com/azimul-kabir/actua/issues/852)) |
| Schedule posting (automatic and "post today") | `addTransactions` → `runRules` with `schedule` set ([`schedules/app.ts#L574-L599`](https://github.com/actualbudget/actual/blob/59fe126f637d858c061e1eeedbef5436c8f2225a/packages/loot-core/src/server/schedules/app.ts#L574-L599)) | `SchedulePoster` / `postScheduleTransaction` → `createTransaction(applyRules = true)` | Match |
| Bank sync (SimpleFIN, GoCardless, Enable Banking) | rules run before matching and payee creation; matched rows take rule-derived payee/category/notes where empty ([`accounts/sync.ts#L668-L700`, `#L837`](https://github.com/actualbudget/actual/blob/59fe126f637d858c061e1eeedbef5436c8f2225a/packages/loot-core/src/server/accounts/sync.ts#L837)) | `BankSyncService` → `ImportRules.apply` on every new row before matching (bank name as `imported_payee`, payee resolved by name); matching uses post-rule date, amount and payee; a matched transaction takes rule-derived payee, category and notes where empty; payees are created only for names still used | Match ([#851](https://github.com/azimul-kabir/actua/issues/851)) |
| File import (CSV/OFX/QIF/statements) | `reconcileTransactions` runs rules after resolving each row's payee by name and before creating new payees | `ActuaRepository.importTransactions` → `ImportRules.apply`: same order; a payee is created only for the name a row still uses after rules | Match ([#850](https://github.com/azimul-kabir/actua/issues/850)) |
| Report and transaction filters | `conditionsToAQL` (name joins, transfer/parent exclusions) | `RulesEngine.matches` in the report engines | Same semantics as Actual's filters |

## Exact behavior to preserve

**Fields, types and operators (`shared/rules.ts`):** each condition/action field has a fixed type
(`id`, `string`, `number`, `date`, `boolean`) that determines its valid operator set —
`is`/`isapprox`/`isbetween`/`gt`/`gte`/`lt`/`lte` for dates; `is`/`contains`/`matches`/`oneOf`/`isNot`/
`doesNotContain`/`notOneOf`/`onBudget`/`offBudget` for id fields (`onBudget`/`offBudget` disallowed
on `payee`, `category`, `category_group`); `is`/`contains`/`matches`/`oneOf`/`isNot`/
`doesNotContain`/`notOneOf`/`hasTags`/`hasAnyTag` for strings (`oneOf`/`notOneOf` disallowed on
`notes`; `hasTags`/`hasAnyTag` disallowed on `imported_payee`); `is`/`isapprox`/`isbetween`/`gt`/
`gte`/`lt`/`lte` for numbers; `is` only for booleans. `amount-inflow`/`amount-outflow` are virtual
fields that deserialize to the `amount` field plus an `inflow`/`outflow` option.
`getApproxNumberThreshold(n) = round(abs(n) * 0.075)`.

**Condition evaluation (`condition.ts`):** string comparisons are case-insensitive (both sides
lowercased). `amount` conditions with an `outflow` option reject positive amounts and negate the
field value before comparing; `inflow` rejects negative amounts. `isapprox` on a number uses the
7.5% threshold; on a date it matches a plain date within ±2 days, or — for a *recurring* date value
(an `RSchedule` built from a stored recurrence config, the same shape schedules use) —
`schedule.occursBetween(date-2, date+2)`. Non-approximate `is` on a date dispatches on the stored
value's granularity: an exact `YYYY-MM-DD` compares the full date, `YYYY-MM` compares only
year+month, `YYYY` compares only the year, and a recurring value uses `schedule.occursOn(date)`
(exact occurrence, no tolerance). `gt`/`gte`/`lt`/`lte` on dates only accept exact-date values (not
month/year/recurring) and compare via day math. `hasTags`/`hasAnyTag` extract `#tag` tokens from the
condition value and test each with a `(?<!#)tag([\s#]|$)` boundary regex — `hasTags` requires every
extracted tag to match, `hasAnyTag` requires at least one. `matches` compiles the value as a raw
(non-lowercased on the pattern, case-sensitive as written) regex and never throws — an invalid
pattern is logged and evaluates to `false`. `category`/`category_group` `is`/`isNot` against a null
value are expanded to extra implicit conditions: `is <field> null` also requires
`transfer == false AND parent == false` (a transfer or split-parent transaction never satisfies
"category is (none)"); `isNot <field> null` also requires `parent == false` (a split-parent
transaction never satisfies "category is not (none)", but a transfer does).

**Action execution (`action.ts`, `rule.ts`):** `set` writes the target field's value onto the
transaction, coercing per field type; setting `payee_name` additionally sets `payee` to the sentinel
`'new'` so payee resolution creates a payee row with that name. `set` also supports two advanced,
mutually-exclusive value sources instead of a literal: Handlebars field interpolation with `today`,
and formulas beginning with `=`. Formula variables include transaction fields, account/category
names, current date, and the transaction's running account balance; `BALANCE_OF("account name")`
uses the same date/order-relative balance calculation as Actual. Since Actual 26.11 formulas read
`amount`, `balance`, `parent_amount` and `BALANCE_OF` as everyday amounts (cents ÷ 100) and return the
result as computed: a number-typed target converts it with `amountToInteger` (`Math.round(amount * 100)`),
while a text target receives the plain number (`750`, not `75000`). Evaluation errors leave the target unchanged. Template results are coerced by field type;
invalid template dates use Actual's `9999-12-31` sentinel.
`prepend-notes`/`append-notes` concatenate onto the existing `notes` value (no-op onto an empty
value, i.e. no leading/trailing separator is added, and no separator is inserted between the
existing text and the added text — the action's own literal value must already contain any needed
whitespace/newline). `link-schedule` sets the `schedule` field. `delete-transaction` sets
`tombstone = 1`. `set-split-amount` (`options.method` of `fixed-amount`, `fixed-percent`,
`remainder`, or `formula`) and any `set` action carrying a positive `options.splitIndex` operate on
split actions: non-split actions run on the parent first, indexed actions run on child rows,
fixed-percent splits use the remainder after fixed amounts, and remainder splits divide the remaining
cents evenly with the last remainder absorbing rounding differences. The split parent clears its
payee, as `splitTransaction` does, and the writer persists parent and children together through
`createSplit`.

**Ranking (`rule-utils.ts`):** each condition contributes a fixed score by operator
(`is`/`isNot` 10, `oneOf`/`notOneOf` 9, `isapprox`/`isbetween` 5, `gt`/`gte`/`lt`/`lte` 1,
everything else 0); a rule's total score is doubled if *every* condition's operator is one of
`is`/`isNot`/`isapprox`/`oneOf`/`notOneOf`. Rules are bucketed by `stage` (`pre` → normal
(`null`/unset) → `post`) and, *within* each stage, sorted ascending by score with ties broken by
rule id (a stable, order-independent sort, not "most specific first" — a low-specificity rule in a
stage runs *before* a more specific one in the same stage, and pre-stage rules always run before
every normal/post rule regardless of score).

**Per-transaction orchestration (`transaction-rules.ts: runRules`):** rules are looked up via
first-character/payee indexes (a performance optimization, not a behavior difference) then ranked.
If the transaction being processed is linked to a schedule (`trans.schedule != null`), the schedule's
own rule (looked up via the schedule → rule id mapping) *bypasses condition evaluation entirely* —
its actions always run — while every *other* rule that is linked to any schedule is skipped
entirely; ordinary (non-schedule-linked) rules still run normally, condition-checked as usual. When
the transaction has no linked schedule, every applicable rule (schedule-linked or not) is
condition-checked and applied normally. After each rule application, the payee name is re-resolved
(a pending `payee_name` set becomes a real payee row) and, if the category changed, the category's
current group is tracked so a later notes/formula action referencing category-group context stays in
sync mid-run. `shouldApplyRuleChange` (desktop-client `components/transactions/table/utils.ts`, not
`transaction-rules.ts` itself) decides whether a rule-set field should overwrite a value the user
already typed in the entry form: an empty/zero/false current value is always overwritten; a
non-notes field with any existing value is never overwritten; `notes` is overwritten only if the
new value doesn't already contain the current value as a prepended/appended substring (i.e. the
guard treats a rule's own prior prepend/append as already-applied and doesn't reapply it).

**How rules interact with Scheduled Transactions:** a schedule owns exactly one rule; that rule's
condition list holds up to four recognized slots (payee, account, amount, date) that the scheduler
edits in place, and any other conditions/actions on that rule are preserved verbatim. The schedule's
`date` condition is written as `isapprox` with either an exact date string or a recurring config
(the same shape `runRules`'s recurring-date matching consumes). Manual/automatic posting builds the
transaction directly from the schedule's own resolved fields (not by relying on the rule's condition
match), but `runRules`'s per-transaction bypass above still governs which rule actions apply if/when
a posted or manually-entered transaction is run back through the rules engine.

**How rules interact with Budget Automation:** budget automation reads/writes `goal_def` and
`cleanup_def` category-level JSON, entirely separate from the rules table; the only overlap is that
schedule-template budget rows read amount/date data through the same schedule → rule projection
described above (see `docs/BUDGET_AUTOMATION_PARITY.md`'s schedule-template section).

**How rules interact with imported vs. manually entered transactions:** upstream applies the same
`runRules` path to both a bank-import-created transaction and a manually entered one; the only
difference is which fields are already populated (e.g. `imported_payee` on an import) before rules
run.

**Rule creation/editing UX:** upstream's desktop/web rule editor supports condition/action builders,
"stage" selection, live matching-transaction counts and a list of currently-matching transactions
(`conditionsToAQL`), and a bulk "apply rule now" action that re-runs a rule (or all rules) against
already-existing transactions.

## Actua implementation boundary

Actua's rules engine (`app/src/main/java/com/azimulkabir/actua/data/rules/`) is a from-scratch
Kotlin port following the same architecture as Actuali's `RulesEngine.swift` (a `Bag`/
`TransactionBag` wrapping one transaction's mutable field values), not a line-for-line port of
upstream's class-based `Condition`/`Action`/`Rule`.

- **Schema** (`RuleModels.kt`): `RuleSchema` reproduces upstream's field type table
  (`RuleFieldType.ID/STRING/NUMBER/DATE/BOOLEAN`) and `validOps` reproduces the exact allowed
  operator set per field, including the `onBudget`/`offBudget` restriction to `account` and the
  `oneOf`/`notOneOf` exclusion on `notes`. `Rule.conditionsJson`/`actionsJson` round-trip the exact
  stored field-name aliasing upstream's public API applies internally (`acct` ↔ `account`,
  `description` ↔ `payee`, `financial_id` ↔ `imported_id`, `imported_description` ↔
  `imported_payee`, `transferred_id` ↔ `transfer_id`, `isParent`/`isChild` ↔ `is_parent`/`is_child`).
- **Condition evaluation** (`RulesEngine.evaluate`/`evaluateNumber`/`evaluateText`,
  `RuleDateMatcher`): case-insensitive string comparison, the 7.5% approximate-amount threshold,
  `inflow`/`outflow` amount-sign filtering, `hasTags`/`hasAnyTag` boundary-regex tag matching (ported
  into `TagFilter`, matching the `(?<!#)tag([\s#]|$)` pattern), a non-throwing `matches` regex (an
  invalid pattern evaluates to `false` rather than crashing), and the "category is/isNot (none)"
  transfer/parent special case for the `is` operator (`evaluateText`'s `"is"` branch: empty target
  on the `category` field also requires the transaction be neither a transfer nor a split parent,
  matching upstream's implicit `AND transfer=false AND parent=false` expansion) are all implemented.
  `RuleDateMatcher` implements exact/month/year granularity dispatch for `is` (by counting digits
  after stripping separators) and the ±2-day window for `isapprox` on plain dates, matching
  upstream's date/month/year `parseDateString` branches and its date `isapprox`/`gt`/`gte`/`lt`/`lte`
  comparisons. A date `isbetween` (`RuleDateMatcher.matchesBetween`) takes a pair of exact dates, sorts
  them and includes both ends; a bound that is a month, a year, blank or an impossible day makes the
  condition never match, as upstream rejects it. Zero amounts stay inside inflow and outflow `isbetween`
  ranges. Tests: `RulesEngineTest.dateIsBetween*`, `amountIsBetweenKeepsZeroInsideInflowAndOutflowRanges`.
- **Action execution** (`RulesEngine.apply`, the `Bag` class): `set` (writing the coerced value and,
  for `payee_name`, clearing the resolved `payee` id so a new payee is created from the pending
  name), `prepend-notes`/`append-notes`, `link-schedule`, and `delete-transaction` are implemented
  with template, formula, and split actions. Split inserts are persisted atomically through the
  transaction writer.
- **Ranking** (`RuleRanker.kt`): `score` reproduces `OP_SCORES` exactly, including the "every
  condition is `is`/`isNot`/`isapprox`/`oneOf`/`notOneOf`" doubling rule, and `rank` buckets by stage
  (pre → default → post) then sorts ascending by score with an id tiebreak, matching `rankRules`
  exactly, field for field and tiebreak for tiebreak.
- **Payee-name resolution** (`ActualTransactionWriter.createTransaction`): a `set payee_name` action's
  pending name is resolved to a real (or newly created) payee id after rule application, matching
  upstream's `resolvePayeeNameForRules` step.
- **Manual-entry precedence** (`RuleChangeGuard.kt`): `shouldApplyRuleChange` is a direct, field-for-
  field and case-for-case port of the desktop client's guard, including the notes
  prepend/append-already-applied detection, and gates whether a rule-derived value overwrites a
  value the user already typed in the transaction entry form (`ActuaRepository.saveTransaction`'s
  `applyRules = !transaction.rulesApplied` and `ActualTransactionWriter.createTransaction`'s
  `preserveCategory` parameter).
- **Rule application on write** (`ActualTransactionWriter.createTransaction`): rules run for every
  new, non-transfer-leg transaction unless explicitly suppressed (e.g. reconciliation adjustments,
  transfer legs, or a draft the UI already ran through `previewRules`), matching upstream's uniform
  application to both manually entered and schedule-posted transactions (Actua has no bank-feed
  import path yet — see Deliberate deviations).
- **Report filter reuse** (`CoreReportEngine.kt`): custom report filters are expressed as the same
  `Rule.Condition`/`ConditionsOp` shapes and evaluated with `RulesEngine.matches`, matching upstream's
  reuse of rule condition syntax for report filtering.
- **Schedule-owned rule editing** (`ScheduleConditions.kt`, cross-referenced in
  `docs/SCHEDULED_TRANSACTIONS_PARITY.md`): the four recognized condition slots
  (payee/account/amount/date) are extracted, built and merged exactly as upstream's
  `extractScheduleConds`/`updateConditions`, preserving any other conditions/actions on the rule
  verbatim, and keeping a plain `set amount` action in sync with the amount condition.
- **UI** (`RulesScreen.kt`): list/search, stage selection, condition/action builders (including
  multi-select for `oneOf`/`notOneOf`, the AND/OR match-mode toggle, disclosure of schedule-owned
  rules, and split action authoring with parent-field formula access), live matching-transaction
  count and expandable preview list in the editor, "Apply rule now" bulk execution across
  existing transactions, and Actual-compatible CRDT create/update/delete are implemented for the supported
  condition/action schema described above.

## Deliberate deviations and known gaps

- **"Apply rule now" bulk re-application and live matching preview**: Supported in Actua
  ([#1146](https://github.com/azimul-kabir/actua/issues/1146), [#1156](https://github.com/azimul-kabir/actua/pull/1156)).
  The rule editor evaluates conditions against existing live transactions in real time, displaying the
  matching count and an expandable candidate list. Users can trigger "Apply rule now" to re-run the
  rule across existing transactions in an atomic CRDT batch.
- **Bank sync and file import** run rules in the same order as Actual
  ([#851](https://github.com/azimul-kabir/actua/issues/851), [#850](https://github.com/azimul-kabir/actua/issues/850)). See "Where rules run" above.
- **Template and formula actions are applied but not authored; split actions are both.** Rules
  created in Actual with these actions run in Actua ([#888](https://github.com/azimul-kabir/actua/pull/888)).
  Actua's rule editor creates and edits split actions ("Set split amount" with fixed-amount,
  fixed-percent, remainder, or formula, and an "Applies to" split line on `set` actions, up to 10 lines;
  [#1119](https://github.com/azimul-kabir/actua/issues/1119); split rule formulas can access parent
  fields, [#1147](https://github.com/azimul-kabir/actua/issues/1147), [#1157](https://github.com/azimul-kabir/actua/pull/1157)).
  In Actua, a split amount formula can read a named account’s balance before the transaction with
  `BALANCE_OF("Loan")`. For example, use `=BALANCE_OF("Loan") * 0.06 / 12` for the interest
  expense on a negative loan balance at 6% APR, and use a remainder line with the loan account
  as the transfer payee for principal.
  It does not create general non-split template or formula actions and keeps their stored JSON unchanged.
- **Category learning** (upstream's `updateCategoryRules`, which creates or updates a payee's
  category rule after the same category is used repeatedly for that payee) runs on transaction-form
  saves, honouring the `learn-categories` preference and `payees.learn_categories`
  ([#901](https://github.com/azimul-kabir/actua/pull/901)). See
  [PAYEES_PARITY.md](PAYEES_PARITY.md#5-favorite-learn_categories-and-category-learning).

## Result

`docs/ACTUAL_26_9_COMPATIBILITY.md`'s Rules row is updated to point here instead of its prior
un-itemized "documented supported condition/action subset" note, and `BACKEND_PARITY.md`'s rules
bullets are unchanged in substance (they already summarize this same coverage) but now cite this
document as the audited parity reference.
