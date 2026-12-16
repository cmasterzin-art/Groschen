# Budget automation parity

Issue [#56](https://github.com/azimul-kabir/actua/issues/56) tracks Actua's staged port of
Actual's experimental goal-template and cleanup automation system. This document fixes the
behavioral reference before broadening mutation support.

## Upstream references

The audited references are Actual commit
[`2fc69915`](https://github.com/actualbudget/actual/commit/2fc69915c21fd61071d7913ffb7382dcf38d5857)
and Actuali commit
[`ce60837f`](https://github.com/MattFaz/actuali/commit/ce60837f1c672eb29e1e1a9a5f285c66fa282be5).
The primary implementation points are Actual's
[`goal-template.ts`](https://github.com/actualbudget/actual/blob/2fc69915c21fd61071d7913ffb7382dcf38d5857/packages/loot-core/src/server/budget/goal-template.ts),
[`category-template-context.ts`](https://github.com/actualbudget/actual/blob/2fc69915c21fd61071d7913ffb7382dcf38d5857/packages/loot-core/src/server/budget/category-template-context.ts),
and [`cleanup-template.ts`](https://github.com/actualbudget/actual/blob/2fc69915c21fd61071d7913ffb7382dcf38d5857/packages/loot-core/src/server/budget/cleanup-template.ts).
Actuali's portable orchestration is in
[`GoalTemplateEngine.swift`](https://github.com/MattFaz/actuali/blob/ce60837f1c672eb29e1e1a9a5f285c66fa282be5/Actuali/Actuali/Services/Budget/GoalTemplateEngine.swift)
and its editor model is in
[`BudgetAutomations.swift`](https://github.com/MattFaz/actuali/blob/ce60837f1c672eb29e1e1a9a5f285c66fa282be5/Actuali/Actuali/Services/Budget/BudgetAutomations.swift).

## v26.9.0 template matrix ([#668](https://github.com/azimul-kabir/actua/issues/668))

Re-audited against Actual [v26.9.0 (`59fe126f`)](https://github.com/actualbudget/actual/tree/59fe126f637d858c061e1eeedbef5436c8f2225a)
(`CTC` = [`category-template-context.ts`](https://github.com/actualbudget/actual/blob/59fe126f637d858c061e1eeedbef5436c8f2225a/packages/loot-core/src/server/budget/category-template-context.ts)). The older `2fc69915` references below are kept
for history.

**Evidence.** The [`budget-templates-parity`](../.github/workflows/budget-templates-parity.yml) workflow
([`tools/budget-templates/`](tools/budget-templates/README.md)) runs Actual's engine through
`@actual-app/api` 26.9.0 and Actua's planner on two identical synthetic budgets: apply for 2026-08,
overwrite for 2026-09 and month-end cleanup for 2026-10. It then compares every category's budgeted
amount, `goal` and `long_goal`. "Check" names the category in that budget. Cells that still differ
are listed with their issue in `tools/budget-templates/known-divergences.json`, which the check keeps
current. First clean run: [run 37292113992](https://github.com/azimul-kabir/actua/actions/runs/37292113992).
Some cells are knock-ons rather than separate divergences: remainder, percent of available funds,
and the scarce-funds September schedule all depend on how much other templates took.

| Behavior | Actual | Actua | Status | Check |
| --- | --- | --- | --- | --- |
| Simple `#template 50`, `up to N` | [`runSimple`, `checkLimit`](https://github.com/actualbudget/actual/blob/59fe126f637d858c061e1eeedbef5436c8f2225a/packages/loot-core/src/server/budget/category-template-context.ts#L568-L678) | `BudgetTarget.fromGoalDef` reads `simple` as a FIXED row (`simple = true`) with its inline limit; `suggestedBudget` returns the monthly amount, or the cap less last month's balance; the cap joins `effectiveCap`; notes without `-N` get priority 0 | Match ([#854](https://github.com/azimul-kabir/actua/issues/854)) | T Simple, T Notes stored |
| Periodic: every N days/weeks/months/years from `starting` | [`runPeriodic`](https://github.com/actualbudget/actual/blob/59fe126f637d858c061e1eeedbef5436c8f2225a/packages/loot-core/src/server/budget/category-template-context.ts#L700-L754) | `BudgetTarget.fixedSuggestedBudget` | Match (budget) | T Periodic month/week/2 months |
| By date (`by`), sibling batching | [`runBy`](https://github.com/actualbudget/actual/blob/59fe126f637d858c061e1eeedbef5436c8f2225a/packages/loot-core/src/server/budget/category-template-context.ts#L908-L988) | `BudgetTemplatePlanner.combinedByDate` | Match for a future target | T By date |
| By date, repeating or annual after the target passed | rolls forward and interpolates (`runBy`); a passed non-repeating target is an error | `BudgetTemplatePlanner.byDateRequest` rolls forward and interpolates; a passed non-repeating target is listed as unsupported | Match ([#856](https://github.com/azimul-kabir/actua/issues/856)) | T By annual |
| Spend (`by … spend from`) | [`runSpend`](https://github.com/actualbudget/actual/blob/59fe126f637d858c061e1eeedbef5436c8f2225a/packages/loot-core/src/server/budget/category-template-context.ts#L756-L823) | by-date with `allowEarlySpending` | Match in the checked case (no earlier spending) | T Spend |
| Average of N months, with adjustment | [`runAverage`](https://github.com/actualbudget/actual/blob/59fe126f637d858c061e1eeedbef5436c8f2225a/packages/loot-core/src/server/budget/category-template-context.ts#L871-L906), [`getCategoryAverage`](https://github.com/actualbudget/actual/blob/59fe126f637d858c061e1eeedbef5436c8f2225a/packages/loot-core/src/server/budget/actions.ts#L388-L414) | `BudgetTarget.averageSpending` | Match ([#860](https://github.com/azimul-kabir/actua/issues/860)); the window is limited to the six months of downloaded history | T Average, T Average refund, T Average adjusted |
| Copy from N months ago | [`runCopy`](https://github.com/actualbudget/actual/blob/59fe126f637d858c061e1eeedbef5436c8f2225a/packages/loot-core/src/server/budget/category-template-context.ts#L687-L698) | `suggestedBudget` (`COPY`) | Match | T Copy |
| Percentage of an income category / all income | [`runPercentage`](https://github.com/actualbudget/actual/blob/59fe126f637d858c061e1eeedbef5436c8f2225a/packages/loot-core/src/server/budget/category-template-context.ts#L825-L869) | `requestedAtPriority` | Match | T Percent salary, T Percent all income |
| Percentage of available funds | `runPercentage` with the priority's starting funds | `requestedAtPriority` with the same start | Same rule; the checked value is a knock-on | T Percent available |
| Percentage of previous month's income | `runPercentage` (`previous`) | `requestedAtPriority` (last month's income history) | Match ([#859](https://github.com/azimul-kabir/actua/issues/859)) | T Percent previous |
| Refill to a monthly cap | [`runRefill`](https://github.com/actualbudget/actual/blob/59fe126f637d858c061e1eeedbef5436c8f2225a/packages/loot-core/src/server/budget/category-template-context.ts#L680-L685) | `requestedAtPriority` | Match | T Refill |
| Refill or limit with a weekly/daily cap | cap scaled to the month (`checkLimit`) | `capForMonth` | Match ([#858](https://github.com/azimul-kabir/actua/issues/858)) | T Refill weekly |
| Limit with carryover over the cap (`hold` false/true) | releases the excess or holds it (`checkLimit`) | `releasedByLimit` | Match (budget) | T Limit release, T Limit hold |
| Remainder by weight, with a cap | [`distributeRemainder`, `runRemainder`](https://github.com/actualbudget/actual/blob/59fe126f637d858c061e1eeedbef5436c8f2225a/packages/loot-core/src/server/budget/goal-template.ts#L17-L36) | `distributeRemainder` | Match for the cap; the checked split is a knock-on (same cent placement) | T Remainder 1–3, T Remainder capped |
| `#goal` (long-term goal) | `runGoal` | `targetBalanceGoal` | Match | T Goal only, T Goal and fixed |
| Schedule due this month, `full` | [`runSchedule`](https://github.com/actualbudget/actual/blob/59fe126f637d858c061e1eeedbef5436c8f2225a/packages/loot-core/src/server/budget/schedule-template.ts#L315-L400) | `ScheduleTemplateFunding.request` | Match (budget) | T Schedule monthly, T Schedule full |
| Schedule not due this month (sinking fund) | `getSinkingContributionBreakdown` | `ScheduleTemplateFunding.request` | Match (budget, goal) ([#857](https://github.com/azimul-kabir/actua/issues/857)) | T Schedule quarterly |
| Apply skips budgeted categories; Overwrite recalculates | [`processTemplate`](https://github.com/actualbudget/actual/blob/59fe126f637d858c061e1eeedbef5436c8f2225a/packages/loot-core/src/server/budget/goal-template.ts#L217-L300) (`force`) | `preview(overwriteExisting)` | Match | T Prebudgeted |
| Priority order and available-funds clamp (priority 0 unclamped) | `computeTemplates`, `runTemplatesForPriority` | `preview` priority loop | Same rule; September's scarce-funds values are knock-ons, and notes default to priority 1 ([#854](https://github.com/azimul-kabir/actua/issues/854)) | September rows |
| Notes re-read before applying (`storeNoteTemplates`) | [`applyTemplate`](https://github.com/actualbudget/actual/blob/59fe126f637d858c061e1eeedbef5436c8f2225a/packages/loot-core/src/server/budget/goal-template.ts#L71-L91) | `ActuaRepository.refreshNoteTemplates` (`NoteTemplateRefresh`) runs when the template preview opens: notes-managed `goal_def` is re-read from the note, or cleared when the note has no directive; a malformed note keeps the prior definition | Match ([#855](https://github.com/azimul-kabir/actua/issues/855)) | T Notes only |
| Monthly `goal`/`long_goal` cells (underfunded/overfunded status) | `goal` = full request, `long_goal` only for `#goal` | `BudgetTemplatePlanner.preview`: `goal` = the category's full request (after the cap, before the available-funds clamp; null when no priority ran), `long_goal` 1 only for `#goal`, null otherwise | Match ([#853](https://github.com/azimul-kabir/actua/issues/853)) | every template row |
| Whole-number rounding when the budget hides decimals | `removeFraction` | `BudgetTemplatePlanner.removeFraction` (synced `hideFraction` only) | Match ([#861](https://github.com/azimul-kabir/actua/issues/861)) | every category, "(whole units)" |
| One invalid category stops the whole run | `computeTemplates` returns errors and writes nothing | skips and names unsupported categories, applies the rest | **Intentional** | – |
| Month-end cleanup: global and group sources, weighted sinks, overspent fill | [`cleanup-template.ts`](https://github.com/actualbudget/actual/blob/59fe126f637d858c061e1eeedbef5436c8f2225a/packages/loot-core/src/server/budget/cleanup-template.ts) | `CleanupTemplatePlanner` | Match; sources write `long_goal = 0` ([#853](https://github.com/azimul-kabir/actua/issues/853)) | C rows |
| Set budgets to zero | [`setZero`](https://github.com/actualbudget/actual/blob/59fe126f637d858c061e1eeedbef5436c8f2225a/packages/loot-core/src/server/budget/actions.ts#L261-L274) | `ZeroBudgetPlanner` | Match, including tracking-budget income ([#862](https://github.com/azimul-kabir/actua/issues/862); not in the check) | – |

## Upstream fixes after 26.9.0 (#1799)

Five template changes landed in Actual's `master` ahead of its next stable release, audited at
[`96038cd`](https://github.com/actualbudget/actual/tree/96038cd85fc62eac8dae7cd56d51b9d6d71f9e3d).
The 26.9.0 matrix above is unchanged; these rows are the delta.

| Upstream change | Upstream behavior | Actua | Status |
| --- | --- | --- | --- |
| [#9462](https://github.com/actualbudget/actual/pull/9462): passed one-off targets | A non-repeating `by` or `spend` target whose month has passed is set aside, the category's other targets still run, and a category with nothing else is left alone with a warning. `runBy` and `runSpend` never budget below 0, so money already held beyond the target stays. | `BudgetTemplatePlanner.preview` drops passed one-off save-by-date targets before planning and lists categories with nothing else in `passedTargetCategories` (previously the whole category was reported as unsupported). `byDateRequest` clamps at 0. Actua has no `spend` target. | Fixed (`BudgetTemplatePlannerTest`) |
| [#9613](https://github.com/actualbudget/actual/pull/9613): a schedule with no amount | Budgets 0 instead of failing, and takes no adjustment | The repository keeps such a schedule as a 0 funding entry (`hasAmount = false`) instead of dropping it, which left the category's automation unresolved. `ScheduleTemplateFunding` skips its adjustment. | Fixed (`ScheduleTemplateFundingTest`) |
| [#9316](https://github.com/actualbudget/actual/pull/9316): schedule rule with a split that has no category | The schedule rule is run on a transaction with no category, and only the splits assigned to the budgeted category count | Actua does not run the schedule's rule actions: it reads the amount condition and the rule's `set category` action only. A rule that splits the schedule across categories is therefore not apportioned, with or without this fix. | **Divergence**, not fixed here: needs the rule simulation described below |
| [#8862](https://github.com/actualbudget/actual/pull/8862): schedule forecast smoothing | `runScheduleForecast` projects 60 months of outflow from the schedules' occurrences, linked payments, this month's spending and future unlinked transactions, then solves for the smallest contribution that keeps the projected balance non-negative, using up a surplus before asking for more. Completed schedules still count up to their last payment. | Actua keeps the 26.9.0 sinking-fund formula in `ScheduleTemplateFunding`, which works from schedule facts alone and has no access to transactions. It also leaves completed schedules out. | **Divergence**, not fixed here: porting needs a transaction-backed projection (below) |
| [#9405](https://github.com/actualbudget/actual/pull/9405): "Average of previous weeks" | New `weeklyAverage` template (`numWeeks`, `weekday`, optional adjustment; note syntax `average N weeks on <weekday>`). It averages the `numWeeks` complete 7-day weeks before the month (ending yesterday for a month that has not started), leaves out weeks before the category's first transaction, keeps the average unrounded, applies the adjustment per week, and budgets it once for every `weekday` in the month. | `BudgetTarget.HistoricalMode.WEEKLY_AVERAGE`, `WeeklyAverage` (window, trim, weekday count) and `ActualBudgetDatabase.weeklySpendingHistory` (daily on-budget sums with the category's first transaction, read only for categories that use it). Read from and written to `goal_def` as `weeklyAverage`, parsed from notes, and offered in the automation editor under "From history". A row with a missing weekday or fewer than one week stays unsupported and read-only, as every unknown type does. | Match (`WeeklyAverageTest`) |

The two remaining divergences share one prerequisite: a repository projection that gives the planner each
schedule's rule simulated per category (amount, `set amount` and split actions run through `RulesEngine`) and the
transactions the forecast reads (payments linked to the schedule, this month's spending and future unlinked
transactions in the category, and each completed schedule's last payment). They are left for their own issues
rather than ported here, because the forecast is a large new calculation that can't be verified without a device
or Actual fixtures.

## Exact behavior to preserve

- Templates are evaluated by priority across all categories, not category-by-category to completion.
- Normal application does not replace a non-zero budget cell; overwrite explicitly does.
- Existing budgeted funds managed by a template return to the available pool before recalculation.
- Balance limits are applied before contributions, remainder templates share funds by weight, and
  available funds clamp ordinary contributions.
- Note-managed templates refresh `goal_def`; UI-managed templates keep `template_settings.source = ui`.
- Budget and goal writes from one application are committed as one synchronized mutation batch.
- A dry run is read-only and reports category effects before application.
- Cleanup sources and weighted sinks are grouped by cleanup-group identity and run at month end.
- Cleanup never funds overspent categories or sinks from a negative To Budget: the shared pool and each group pool must be positive before anything is allocated, matching upstream [#9625](https://github.com/actualbudget/actual/pull/9625) (covered by `CleanupTemplatePlannerTest`).
- Invalid or unknown definitions stop or skip the affected operation with an explicit explanation;
  they are never approximated as a different template type.

## Actua implementation boundary

Actua currently reads and edits these exact UI-managed projections, using Actual's own seven
automation types plus its two standalone options: fixed amount, cover schedule, save-by-date,
percentage of income, from-history (recent-month average, average of previous weeks, or prior-month copy), refill-to-cap,
whatever-is-left (remainder), balance-cap (limit), and long-term goal. Balance-cap and long-term-goal
rows update Actual's monthly `goal` and `long_goal` values without requesting
budget funds. The whole-budget
action now provides a read-only preview for these supported targets, identifies unchanged rows,
shows the net budget change, and discloses categories with unsupported definitions. Confirming the
preview writes all changed budget cells in one CRDT/database batch. A stale preview is rejected if
any involved budget cell changed before confirmation. Reapplying the same plan is a no-op.

Categories containing only those supported UI-managed types can now hold and edit multiple
automations in one list. Saving replaces `goal_def` and its UI source marker together through the
existing CRDT mutation path. Categories containing any unknown type, or a notes-managed definition,
remain read-only so Actua never drops or rewrites constructs it does not understand. Whole-budget
preview now evaluates supported contributions across categories in ascending upstream priority,
returns existing template-managed budget amounts to the available pool, batches sibling save-by-date
goals, applies refill caps, and clamps positive-priority contributions to available funds. Imported
priorities are preserved when an automation is edited and saved. The preview identifies categories
whose requested contribution was limited before the user confirms the atomic write. Normal Apply
leaves non-zero budget cells unchanged; the separately labelled Overwrite action returns their funds
to the available pool and recalculates them, matching the upstream distinction. Budget amounts and
goal values from one confirmation are stale-checked and committed in one synchronized CRDT batch;
orphaned monthly goals are cleared after their definition is removed. UI-managed remainder rows
with positive integer weights are also editable. After ordinary priorities consume their funding,
the planner divides the remaining Ready to Budget amount proportionally by weight across eligible
remainder categories, preserves every cent through deterministic rounding, and includes the result
in the same preview and atomic confirmation path. Remainder rows with an embedded daily, weekly,
or monthly cap are now accepted as editable supported definitions and their per-month limit is
applied before the remainder allocation is finalized. The preview identifies every category with
such a cap. Daily limits multiply by the selected calendar month's length; weekly limits count
occurrences from the stored weekly start date that fall in the selected month. If prior-month
carryover already exceeds the cap, `hold=true` preserves it and budgets nothing, while `hold=false`
emits the negative excess release that Actual uses to return the excess to Ready to Budget.
Remainder distribution uses integer-cent quotient/remainder allocation in stable category order,
so repeated previews and applications are deterministic.

Percentage sources now support current-month `available funds`, `all income`, and exact income
category IDs/names present in the downloaded budget, editable from the automation editor's
"Income source" picker (previously limited to `available funds` in the UI, though the codec
always accepted an arbitrary source). Previous-month sources use the named income category's
received amount, or all income, from the month before. Percentage automations
use their source value at the start of the priority and are clamped by the same available-funds
rules as other positive-priority contributions.

Cover-schedule and from-history (average) automations expose Actual's `adjustment`/`adjustmentType`
"increase"/"decrease" modifier: a signed percentage scales the computed amount, a signed fixed
amount is added to it, and the result is clamped at zero. From-history's copy mode carries no
adjustment upstream, so the editor hides it there and any stored value is dropped on encode.

Schedule-template rows have an exact, lossless UI codec for their stable `scheduleId`/`name`
reference. The repository projects active schedules into recurrence-aware funding facts, including
fixed and recurring dates, range midpoint amounts, completed/past handling, and monthly occurrence
counts. Resolved schedule rows participate in the same priority, Ready to Budget clamp, preview,
stale-check, and atomic confirmation path as other templates. Missing, malformed, completed, or
unsupported schedule references remain read-only and are disclosed instead of being treated as
zero-dollar contributions. Schedule and save-by-date templates must share one priority, matching
Actual's validation rule.

Notes-managed templates are parsed from category notes before their `goal_def` is refreshed.
Supported note directives retain `template_settings.source = notes` and remain evaluable while
the editor stays read-only. Malformed notes or notes containing any unsupported directive update
only the note text and leave the prior definition untouched.

## Slice 9: cleanup source/sink groups

Faithful reference: Actual's
[`cleanup-template.ts`](https://github.com/actualbudget/actual/blob/2fc69915c21fd61071d7913ffb7382dcf38d5857/packages/loot-core/src/server/budget/cleanup-template.ts),
[`cleanup-template-notes.ts`](https://github.com/actualbudget/actual/blob/2fc69915c21fd61071d7913ffb7382dcf38d5857/packages/loot-core/src/server/budget/cleanup-template-notes.ts),
[`cleanup-groups.ts`](https://github.com/actualbudget/actual/blob/2fc69915c21fd61071d7913ffb7382dcf38d5857/packages/loot-core/src/server/budget/cleanup-groups.ts),
and the `cleanup-template.pegjs` grammar at the same commit.

Cleanup is entirely notes-managed: `#cleanup source`, `#cleanup sink [weight]`, `#cleanup
<group> source`, `#cleanup [<group>] sink [weight]`, and a bare `#cleanup <group>` (overspend)
are parsed from every category's note into `cleanup_def` (a JSON array of `{role, groupId,
weight}` rows) and `cleanup_groups` (named pools), mirroring `storeNoteCleanups()` and
`tombstoneOrphanCleanupGroups()`. There is no UI editor for cleanup rows, matching upstream.
Group names resolve case-insensitively; a re-scan un-tombstones a matching existing group rather
than duplicating it, and un-referenced groups are tombstoned, never deleted.

Cleanup-group-scoped rows (`groupId != null`) run first, one isolated pool per group: valid
(non-negative-balance) sources sum into the pool; a group with no sinks and no overspend rows is
left untouched and reported with an explicit warning instead of silently zeroing its sources;
otherwise the pool first funds that group's overspent, non-`carryover` categories (partial fill
allowed), then splits any remainder across that group's weighted sinks. Global rows (`groupId ==
null`) return each source's leftover to the shared Ready-to-Budget pool and reset its `goal`/
`long_goal`, followed by an unconditional overspend auto-fill of every non-income, non-`carryover`
category (whether or not it participates in any cleanup group) from that growing shared pool, and
finally any remainder splits across global weighted sinks.

A whole-budget "Month-end cleanup" action previews every proposed budget and goal change plus
warnings and invalid categories before anything is written; confirming writes the batch through
the existing `applyTemplate` atomic, stale-checked budget/goal path (the same one whole-budget
templates use), so a cleanup can never partially apply or silently overwrite budget cells changed
after the preview was taken. Reapplying an already-current preview is a no-op, giving idempotent
recovery if a batch is retried. Categories whose `cleanup_def` fails to parse (or whose weight or
role is not one Actua recognizes) are disclosed by name and left completely untouched — never
approximated as a supported row.

**Deliberate deviation from upstream:** weighted sink and cleanup distribution uses deterministic
integer-cent quotient/remainder allocation (`allocateByWeight`) so every distribution sums exactly
to the pool being divided. Upstream instead rounds each sink independently with `Math.round()`,
which can drift by a cent and relies on a final live-recompute clamp against Ready to Budget to
correct it. Actua's simulation is sequential and in-memory (`assigned`/`balance`/`toBudget` deltas
against the read model) rather than upstream's per-write live SQL-sheet recomputation, which is an
intentional, behavior-equivalent simplification for the same reason: this codebase never bypasses
Actual's CRDT writers, so there is no live SQL view to recompute against mid-batch. `cleanup_def`
rows attached to unrecognized JSON shapes remain untouched by design; there is currently no
`cleanup_def` variant Actua deliberately drops beyond malformed/unparseable notes and definitions.