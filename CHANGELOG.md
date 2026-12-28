# Changelog

All notable user-facing changes to Actua are recorded here. This project uses [Semantic Versioning](https://semver.org/) where practical. Versions marked `beta` were testing builds and may have contained incomplete workflows or required a clean reinstall before a future production release.

## Groschen 0.9.0

- A Home action center groups today's priorities and opens their source. Known items remain visible when another source cannot be checked; incomplete checks never become an all-clear.
- The seven-day spending plan, optionally through the next reliable receipt this month, reserves the entire month's open outflows and safety margin. Expected income is not available cash. Simulating a purchase on a chosen date shows the difference between exceeding the period allowance and falling short for the month, without adding a ledger entry.
- Bank account overviews now open a comparison in the forecast calendar. A candidate is scoped to the selected account and requires an explicit review before linking. Stale or partial bank data is not proof of settlement. Confirm and Undo recheck their inputs; neither action merges or deletes statement rows.
- Reports now provide a guided monthly close: posted movements, categories, limits, transfers into and out of reserves, available dated balances, and preparation for the following month. The review does not lock past months or claim that a present balance was historical.
- An optional Essential Home view keeps the daily essentials without replacing custom Complete-mode settings or hiding access to other modules.
- Version code 11 follows 0.8.0 (10). Before installing over an existing build, verify the exact APK package and signing certificate. The [acceptance checklist](RELEASE_SMOKE_TEST.md#groschen-090-daily-routine) distinguishes reproducible fixture checks from physical-device and live-bank acceptance.

## Groschen 0.8.0

- Home and Forecast distinguish unavailable data from a confirmed zero. Undated commitments stay off the dated calendar; an unknown scheduled amount suspends the forecast. A doubtful forecast withholds its allowance and projected balances; a single exact-amount suggestion alone still reserves the outflow and does not confirm payment.
- The register reports the net of posted, filtered rows. Filtering a split receipt by category counts only matching lines, including refunds. Removing a filled split prompts before changing the draft. Tracking budgets surface exceeded, reached and approaching category limits; category review accepts searches without accents.
- Bank panels separate cards and identify partial balances; statement searches show a filtered total, not the account balance. Pluggy discovery/retry is scoped to the selected application. A successful refresh has a source and date when available; disconnecting a bank link keeps ledger history. An unknown amount or currency is not a zero-BRL asset. Historical bank data retained on a partial refresh belongs to the same verified source, and stale bill history is not evidence of payment.
- The bills calendar shows a missing statement separately from zero due or paid. It no longer substitutes a card’s live balance or a different month’s statement. Posting and skipping a scheduled occurrence require confirmation. Loan payoff is an estimate, with an explicit interest rate and correct month-end handling.
- Hidden balances also mask sensitive totals in the revised charts, tables and feedback. Searches distinguish loading, errors and no results. Statement import checks matches per destination and keeps the review open when a write fails. Legacy notification captures without a budget identity require explicit review instead of automatic import. A local opaque capture receipt commits atomically with the ledger write and survives database export/backup, preventing duplicate delivery without assigning a new FITID or storing financial data in the receipt. Local backup export, import and restore describe their different effects; import adds a validated archive without restoring the ledger and may mirror or upload backups to configured destinations. Same-second copies no longer overwrite one another. In-place restore preserves the live cloud identity and resets sync state; an explicitly incompatible identity is rejected.
- The [candidate acceptance checklist](RELEASE_SMOKE_TEST.md#groschen-080-daily-use) covers duplicate account names, two Pluggy applications, privacy, upgrade and recovery. Connector capabilities depend on consent and available data; neither live-bank nor physical-device acceptance has been performed for 0.8.0.

## Groschen 0.7.0

### Added

- Two local Pluggy application profiles can import into one budget. Existing 0.6.0 device credentials stay in Profile 1. Verified links follow their original application across slot changes, including investments and colliding account IDs. Old links with ambiguous ownership (for example, in a server-backed budget that also used a local application) pause for explicit relinking to the existing account rather than guessing. Removing one profile keeps the other and all imported ledger entries.
- Nubank and Itaú bank panels distinguish data the bank supplied from data it did not share. Used credit is not presented as an issued bill. Itaú's automatic investment is part of the bank balance, not an additional balance; a potentially overlapping investment is flagged instead of added twice.

### Fixed

- A statement debit with the same amount and a nearby date no longer automatically marks a commitment paid. One exact suggestion stays reserved until confirmed; several plausible candidates remain ambiguous. Undo keeps the original statement row.
- A credit-card refund, other unallocated credit or lower aggregate card balance no longer settles an unrelated bank-reported bill. A payment must be attributable to the specific bill. The bank-reported bill takes precedence over locally inferred cycles.
- Pending incoming bank credits do not inflate the daily allowance or settle a commitment; pending debits remain conservative.
- Pluggy requests reject redirects, repeated pagination cursors and malformed data rather than exposing credentials or returning silent partial success. A failure reading local Pluggy profiles does not prevent refreshing other independent providers.

Bank coverage depends on the connector and consent; this is not a claim of live-bank validation. See the [0.7.0 acceptance checklist](RELEASE_SMOKE_TEST.md#groschen-070-upgrade-and-two-profile-banking).

## Groschen 0.6.0 - 2026-12-25

### Changed

- New look: white sheets on a quiet page, one highlighted figure per screen, and color kept for income, debts and what needs attention
- Home shows the balance beside "Accounts" when the daily forecast is on, no longer repeats it in a block of its own, and leaves out the empty cards block
- The bank panel has four tabs instead of six: yields are under Cofrinhos, and cards are with loans under Credit. The overview shows each figure once
- Accounts, the account register and the budget lead with one figure; cleared, uncleared and reconciled parts open with a tap on the balance
- Budget categories share one list, with a pencil to set or change a limit
- Uncategorized movements and bank differences are a single line that opens what to do, instead of colored boxes

## Groschen 0.5.0 - 2026-12-23

### Added

- Daily spending forecast ("Quanto posso gastar hoje?") on Home: conservative daily allowance until the end of the month in exact cents (always rounded down), free amount, remaining days including today, and next commitment
- Calculation breakdown ("Ver cálculo"): available balance, open commitments, editable safety margin, due-date override, duplicate forecast dismissal with undo, and day-by-day balance projection comparing conservative vs expected income
- Forecast calendar ("Abrir calendário"): monthly commitments with source and lifecycle state (Previsto, A conferir, Pago), projected end-of-day balances, candidate confirmation for ambiguous debits, and reversible unlink that preserves original transactions
- Reversible forecast preferences, overrides and links stored in Actual's `preferences` table (`groschen-forecast-*`), with no SQLite schema changes and no synthetic transactions
- Automatic suspension of the daily suggestion whenever data is incomplete, stale or ambiguous (cofrinho reserve doubts, unknown pot amounts, ambiguous statement matches, missing credit/loan amounts or due dates)

### Fixed

- Excluded starting-balance and off-budget rows from previous-month category comparisons in tracking budgets
- Used actual credit-card detection when computing counterparty keys in batch category review
- Fixed backup archive extraction on Windows where `renameTo` fails on pre-created temp files

## Groschen 0.4.2 - 2026-12-23

### Added

- Tracking budgets open on a new summary: income, spending, result, money saved, optional limits with progress and alerts, real spending where there is no limit, and a comparison with the month before (through the same day while the month is under way). The table stays one tap away in the Budget menu, and envelope budgets are unchanged
- "How this adds up" lists every part of the month down to its cash flow
- Batch review of uncategorized movements: grouped by party, with a proposed category and why, a preview and undo. Proposals follow your rules, the bank-category map, what you did before with the same party, and only then a guess
- New budgets created in Portuguese start with Brazilian categories; an existing budget still on the English defaults is offered the change, keeping ids, rules and history
- Net worth can be confirmed right on Home
- Suggested cofrinho links are grouped, can be picked one by one, previewed and undone
- Each cofrinho shows the rate the bank pays on it

### Changed

- Home, Accounts, Budget and reports share one reading of each movement. Uncategorized movements no longer become income or spending by their sign: they are shown apart, with money in, out and the difference
- Money moved to or from cofrinhos, or between your own accounts, is left out of income and spending, in reports too, unless you gave it a category
- In Portuguese (Brazil), a budget that never chose its formats shows R$ 1.234,56 and 21/12/2026. A saved choice always wins
- CPF and CNPJ numbers are hidden wherever text is shown, in data imported before too. New accounts are named without the tax number. What is stored in transactions does not change
- A cofrinho missing from the bank's list keeps its last value, shown apart, and holds the confirmed total back until it returns or you say it was closed
- Transaction rows give the category and the note more room; Actual's default report names and the text still fixed in English are translated

### Fixed

- A cofrinho's yield that the bank files as a withdrawal is recognized as yield when its description says so
- Bank categories sent only by name, without an identifier, can be mapped
- The new-transactions badge stops at "200+": it is a limit of the badge, and nothing was missing from the import
- "System default" numbers used a decimal point in languages that use a comma

## Groschen 0.4.1 - 2026-12-23

### Added

- Each Mercado Pago cofrinho is read from the bank's reserved balances, with its own screen: name, goal, history, movements and rate
- Cofrinhos screen with the total, month's movements, goals, share of each one, evolution chart and six sort orders
- Balance history of every cofrinho, kept in the budget and its backups, with charts from 7 days to everything
- "Check the total": say whether the cofrinhos are in the balance; until then no total is shown as confirmed
- Suggested links between withdrawals or deposits and a cofrinho, applied only when you accept them
- Credit tab with contracts, outstanding debt, overdue and upcoming installments, and payments found in the statement
- Pix by person or company, told apart by document or account, with monthly repeats and category suggestions
- The type of a movement can be corrected and undone
- Home sections for net worth, cofrinhos and upcoming commitments
- Diagnostics file version 2, which also compares with an older file

### Changed

- The cards tab explains why no card came instead of being hidden
- Transfers to and from reserved balances are recognized by the bank's own type

### Fixed

- A consent without an end no longer reads as valid for thousands of years

## Groschen 0.4.0 - 2026-12-23

### Added

- Mercado Pago panel: opening a linked account shows overview, statement, cofrinhos, yields and card, each figure marked as confirmed, estimated or taken from the statement
- Cofrinhos 2.0: goals, icons, colours, history and monthly evolution, local cofrinhos fed by statement movements, and recognition words per account with a preview
- Yields by day, week, month and year, by account and cofrinho, plus an optional CDI projection that never enters the budget
- Card limits, open and closed bills, and installment plans with what is still to come
- Statement filters by kind of operation (Pix, boleto, refund, cashback and more) and refunds linked to their purchase when only one fits
- Connection diagnostics: what each Pluggy connection delivers, sync history, automatic sync interval and an anonymous technical file
- Bank categories can also map a kind of operation to a budget category

### Changed

- A balance difference shows its possible causes before offering an adjustment
- Card bill payments and transfers between your own linked accounts become transfers when both sides arrive
- Refreshing from the panel asks the bank for its current balance when the connection allows it

### Fixed

- Money the bank invests automatically is no longer added on top of a balance that may already include it
- A failed investments request is reported as an error instead of "no cofrinho found"
- An ended or partly updated connection is named instead of looking empty
- Two equal purchases on the same day are both kept, and a reconnected bank does not repeat old ones
- An estimated yield gives way to the one the bank confirms later
- Card installments from Open Finance are no longer moved one more time by their number
- A card is no longer offered an adjustment to the bank's used limit, which includes future installments
- Opening a cofrinho from the Cofrinhos screen shows its own transactions

## Groschen 0.3.0 - 2026-12-18

### Added

- Bank categories (Settings): choose the budget category for each category Pluggy sends; new uncategorized Pluggy rows get it, and "Apply to uncategorized transactions" fills older ones after a confirmation
- Cofrinhos screen (Home's cofrinhos block or the Accounts menu): each listed cofrinho with balance and the month's money in, out and yield, plus cofrinho movements recognized in the checking statement by editable words
- The amount Pluggy reports as "rendendo" is shown per account on Cofrinhos, with the day it was updated

### Changed

- Home's cofrinhos block also counts statement-recognized movements and opens the Cofrinhos screen

## Groschen 0.2.0 - 2026-12-18

### Fixed

- The bank balance notice compares with the cleared balance, so hand-entered rows the bank has not posted yet do not invite an adjustment.
- Automatic cofrinho pairing keeps the checking account's category, as Actual does for money entering or leaving the budget.
- Daily yield is capped at 0.1% per day since the last sync and skipped while new movements arrive, so an unlisted deposit is not booked as yield.
- Discovery marks investments as "Cofrinho/investimento" and says when no bank lists a cofrinho.
- Mercado Pago (Pluggy on the device): money the bank invests automatically now counts in the account balance

### Added

- "Match the bank" notice on a linked account whose balance differs from the bank's, with a confirmed adjustment
- Cofrinhos: Pluggy investments as linked accounts with money in, money out, transfers to and from checking, daily yield and a Home summary
- Groschen green-and-copper palette as the default, tabular digits and a new app icon

## Unreleased

### Fixed

- Fixed a category's Recent Activity showing transactions from a same-named category in another group ([#2185](https://github.com/azimul-kabir/actua/pull/2185))

### Added

- Bank sync with Pluggy (Meu Pluggy) straight from the device, with no Actual server: credentials stay encrypted on the phone, linked accounts sync on demand, on app open and once a day
- New budgets created in Groschen start in tracking mode, and the budget screen shows each category's limit, what remains and a spent-over-limit bar. Imported and downloaded budgets keep their type
- Added first-launch onboarding with a welcome screen, a choice between connecting to a server or trying the demo, a simpler server form and a budget chooser ([#2183](https://github.com/azimul-kabir/actua/pull/2183))
- Added a Calculator or Phone layout choice for the amount keypad under Manage > Appearance ([#2180](https://github.com/azimul-kabir/actua/pull/2180))

## [3.2.1] - 2026-12-13

### Added

- Added choosing a client certificate (mTLS) from the Android system keystore under Manage > Connection ([#2174](https://github.com/azimul-kabir/actua/pull/2174))

### Changed

- Transaction import now offers payee and tag pickers, like Add transaction ([#2169](https://github.com/azimul-kabir/actua/pull/2169))

### Fixed

- Fixed favorite credit card accounts showing the checking icon on Home ([#2169](https://github.com/azimul-kabir/actua/pull/2169))
- Fixed the Add transaction screen staying open after saving ([#2169](https://github.com/azimul-kabir/actua/pull/2169))
- Fixed the reconcile calculator being hidden behind the floating navigation bar ([#2172](https://github.com/azimul-kabir/actua/pull/2172))

## [3.2.0] - 2026-12-13

### Added

- Added an optional AI assistant that uses your own OpenAI, Claude, Gemini, OpenRouter or OpenAI-compatible provider, and asks before sending ([#2046](https://github.com/azimul-kabir/actua/pull/2046), [#2096](https://github.com/azimul-kabir/actua/pull/2096), [#2083](https://github.com/azimul-kabir/actua/pull/2083), [#2101](https://github.com/azimul-kabir/actua/pull/2101))
- Added AI receipt scanning ([#2046](https://github.com/azimul-kabir/actua/pull/2046), [#2078](https://github.com/azimul-kabir/actua/pull/2078))
- Added AI import for statement images and PDFs Actua can’t read on the device ([#2091](https://github.com/azimul-kabir/actua/pull/2091))
- Added AI transaction drafts from a description ([#2055](https://github.com/azimul-kabir/actua/pull/2055), [#2093](https://github.com/azimul-kabir/actua/pull/2093), [#2094](https://github.com/azimul-kabir/actua/pull/2094), [#2095](https://github.com/azimul-kabir/actua/pull/2095))
- Added AI explanations for changes between spending periods ([#2056](https://github.com/azimul-kabir/actua/pull/2056))
- Added AI category suggestions for uncategorized transactions ([#2058](https://github.com/azimul-kabir/actua/pull/2058))
- Added AI natural-language transaction filters, with an amount filter that saved filters keep ([#2059](https://github.com/azimul-kabir/actua/pull/2059))
- Added AI drafts of rules from selected transactions ([#2062](https://github.com/azimul-kabir/actua/pull/2062), [#2157](https://github.com/azimul-kabir/actua/pull/2157))
- Added AI drafts of custom reports from a description ([#2106](https://github.com/azimul-kabir/actua/pull/2106))
- Added AI suggestions to merge and rename payees ([#2063](https://github.com/azimul-kabir/actua/pull/2063))
- Added client certificate (mTLS) support for servers that require one ([#2070](https://github.com/azimul-kabir/actua/pull/2070))
- Added optional swipe actions on Budget category rows, chosen for each direction ([#2034](https://github.com/azimul-kabir/actua/pull/2034), [#2149](https://github.com/azimul-kabir/actua/pull/2149), [#2150](https://github.com/azimul-kabir/actua/pull/2150))
- Added Categorize as a swipe action for transactions ([#2109](https://github.com/azimul-kabir/actua/pull/2109))
- Added category, account and amount filters to account registers ([#2104](https://github.com/azimul-kabir/actua/pull/2104))
- Added a Use budgeted amounts button to split transactions ([#2060](https://github.com/azimul-kabir/actua/pull/2060))
- Added rule formulas for split amounts, including balance-based loan interest ([#2068](https://github.com/azimul-kabir/actua/pull/2068))
- Added dashboard import and export across budgets ([#2067](https://github.com/azimul-kabir/actua/pull/2067))
- Added opening the other side of a transfer from its Transfer pill ([#2072](https://github.com/azimul-kabir/actua/pull/2072))
- Added a category choice for each captured transaction, and for all at once ([#2090](https://github.com/azimul-kabir/actua/pull/2090))
- Added a setting to place the floating Transaction button on the left or right ([#2125](https://github.com/azimul-kabir/actua/pull/2125))
- Added the column label row to the Card budget table ([#2127](https://github.com/azimul-kabir/actua/pull/2127))
- Added a Show balance impact toggle in Manage ([#2115](https://github.com/azimul-kabir/actua/pull/2115))
- Added English (Canada) as an app language ([#2057](https://github.com/azimul-kabir/actua/pull/2057))

### Changed

- Changed the default tab bar to the floating bar, which stays put while scrolling ([#2146](https://github.com/azimul-kabir/actua/pull/2146))
- Restyled the tab bars and Transaction button, with a round + button and a slimmer bar when labels are off ([#2111](https://github.com/azimul-kabir/actua/pull/2111), [#2117](https://github.com/azimul-kabir/actua/pull/2117), [#2119](https://github.com/azimul-kabir/actua/pull/2119), [#2124](https://github.com/azimul-kabir/actua/pull/2124), [#2139](https://github.com/azimul-kabir/actua/pull/2139), [#2141](https://github.com/azimul-kabir/actua/pull/2141))
- Redesigned the balance impact pill shown after saving a transaction ([#2115](https://github.com/azimul-kabir/actua/pull/2115))

### Fixed

- Fixed a theme change or rotation clearing an unsaved transaction ([#2161](https://github.com/azimul-kabir/actua/pull/2161))
- Fixed a currency or format chosen for one budget also applying to other budgets ([#2135](https://github.com/azimul-kabir/actua/pull/2135))
- Fixed the account picker reopening after a category change on a new transaction ([#2052](https://github.com/azimul-kabir/actua/pull/2052))
- Fixed Add transaction opening with the keypad flashing over the previous screen ([#2121](https://github.com/azimul-kabir/actua/pull/2121))
- Fixed reports and the report builder ending under the floating tab bar ([#2113](https://github.com/azimul-kabir/actua/pull/2113))
- Fixed spacing around the floating Transaction button and the Add tab’s shape ([#2130](https://github.com/azimul-kabir/actua/pull/2130), [#2137](https://github.com/azimul-kabir/actua/pull/2137), [#2143](https://github.com/azimul-kabir/actua/pull/2143))
- Fixed the press highlight on Plan view category rows covering only part of the row ([#2132](https://github.com/azimul-kabir/actua/pull/2132))

## [3.1.0] - 2026-12-07

### Added

- Added a Card or Flat layout style under Manage → Appearance ([#2008](https://github.com/azimul-kabir/actua/pull/2008))
- Added saved filters on Transactions, with date range, category and account filters, and saved searches in Global Search ([#2031](https://github.com/azimul-kabir/actua/pull/2031), [#2035](https://github.com/azimul-kabir/actua/pull/2035), [#2036](https://github.com/azimul-kabir/actua/pull/2036))
- Added optional swipe actions on transactions, chosen per direction under Manage → Transactions & Accounts ([#2033](https://github.com/azimul-kabir/actua/pull/2033))
- Added Undo after deleting transactions, payees or categories and after merging payees ([#2009](https://github.com/azimul-kabir/actua/pull/2009), [#2010](https://github.com/azimul-kabir/actua/pull/2010))
- Added Top Spending and Spending Pace charts to Home ([#2016](https://github.com/azimul-kabir/actua/pull/2016))
- Added what-if loan payoffs with an extra payment, a lump sum or another APR ([#2025](https://github.com/azimul-kabir/actua/pull/2025))
- Added a password-protected settings backup for moving to another phone ([#1963](https://github.com/azimul-kabir/actua/pull/1963))
- Added rule counts and an Unused filter to Manage → Payees ([#2032](https://github.com/azimul-kabir/actua/pull/2032))
- Added Find tags in notes to Manage Tags ([#2027](https://github.com/azimul-kabir/actua/pull/2027))
- Added custom note text for imported transactions ([#2030](https://github.com/azimul-kabir/actua/pull/2030))
- Added `actua://uncategorized` and `actua://tag/<name>` links ([#2022](https://github.com/azimul-kabir/actua/pull/2022))
- Added budget months up to five years ahead ([#1930](https://github.com/azimul-kabir/actua/pull/1930))
- Added category creation from Budget group actions ([#1970](https://github.com/azimul-kabir/actua/pull/1970))
- Added an "Average of previous weeks" budget automation ([#1928](https://github.com/azimul-kabir/actua/pull/1928))
- Added pull to refresh on the Budget tab ([#1961](https://github.com/azimul-kabir/actua/pull/1961))
- Added previous and next arrows and a month or year picker to Reports ([#1954](https://github.com/azimul-kabir/actua/pull/1954))
- Added native Income Breakdown for Actual Budget Tweaks dashboards ([#1965](https://github.com/azimul-kabir/actua/pull/1965))
- Added rolling, multi-line Balance Forecast cards with their largest scheduled inflows and outflows ([#1934](https://github.com/azimul-kabir/actua/pull/1934), [#2026](https://github.com/azimul-kabir/actua/pull/2026))
- Added one-off withdrawals to the Monte Carlo report ([#1935](https://github.com/azimul-kabir/actua/pull/1935))
- Added a Quarterly interval to custom reports ([#1932](https://github.com/azimul-kabir/actua/pull/1932))
- Added an "is between" date condition to rules and custom reports ([#1933](https://github.com/azimul-kabir/actua/pull/1933))
- Added "Go to other side" to transfer details ([#1942](https://github.com/azimul-kabir/actua/pull/1942))
- Added haptic feedback to the calculator keypad and pull to refresh ([#1941](https://github.com/azimul-kabir/actua/pull/1941))
- Added a Rate Actua row to About on Google Play installs ([#1982](https://github.com/azimul-kabir/actua/pull/1982))

### Changed

- AI settings now default to Claude Haiku 5.5 and show an estimated cost per receipt scan ([#2078](https://github.com/azimul-kabir/actua/pull/2078))
- Redesigned the AI settings page with a status card, grouped connection settings and a clearer cost list ([#2080](https://github.com/azimul-kabir/actua/pull/2080))
- AI actions now show a sparkle icon, and the AI settings page shows where to find each AI feature ([#2083](https://github.com/azimul-kabir/actua/pull/2083))
- Moved AI settings to the main Settings page, under Automation ([#2077](https://github.com/azimul-kabir/actua/pull/2077))
- Tapping a transfer's pill in a register now opens the other side of the transfer ([#2072](https://github.com/azimul-kabir/actua/pull/2072))
- Moved app settings and tools into Manage, with a new Appearance page ([#1988](https://github.com/azimul-kabir/actua/pull/1988))
- Moved budget settings to the Budget tab and Manage → Dates & schedules ([#1980](https://github.com/azimul-kabir/actua/pull/1980))
- Redesigned the Budget toolbar with a centred month selector and a single Budget menu ([#1978](https://github.com/azimul-kabir/actua/pull/1978))
- Changed category and group management and reordering to happen directly in Budget ([#1971](https://github.com/azimul-kabir/actua/pull/1971), [#1973](https://github.com/azimul-kabir/actua/pull/1973))
- Changed Plan view rows to use the same tap targets as Table view ([#2018](https://github.com/azimul-kabir/actua/pull/2018))
- Made transaction rows more compact, with tag pills and notes beside the category ([#2014](https://github.com/azimul-kabir/actua/pull/2014), [#2016](https://github.com/azimul-kabir/actua/pull/2016))
- Changed Home favorites to follow Budget and Accounts display settings, and aligned Budget and Reports headers ([#2013](https://github.com/azimul-kabir/actua/pull/2013))
- Made accounts easier to reorder, with sorting by name or balance ([#2007](https://github.com/azimul-kabir/actua/pull/2007))
- Restyled the Accounts menus to match the Budget menu ([#2007](https://github.com/azimul-kabir/actua/pull/2007))
- Centred the Reports month selector and removed Search from Reports ([#2004](https://github.com/azimul-kabir/actua/pull/2004))
- Changed "Use accent color" to also recolor income and paid marks, and moved it to Manage → Appearance ([#1986](https://github.com/azimul-kabir/actua/pull/1986), [#1988](https://github.com/azimul-kabir/actua/pull/1988))
- Changed nearby payees to use session-only precise location on Android 17 ([#1977](https://github.com/azimul-kabir/actua/pull/1977))
- Changed GoCardless and Enable Banking authorization to return to Actua automatically on supported servers ([#1943](https://github.com/azimul-kabir/actua/pull/1943))
- Added a note to Bank Sync that credentials stored on the server are shared by its users ([#1940](https://github.com/azimul-kabir/actua/pull/1940))

### Fixed

- Fixed the display currency switching to US dollars after updating to 3.0.0 ([#1952](https://github.com/azimul-kabir/actua/pull/1952))
- Fixed payment screenshot scanning picking the payment channel instead of the bank card ([#2024](https://github.com/azimul-kabir/actua/pull/2024))
- Fixed discounted Chinese order screenshots using the pre-discount total ([#1925](https://github.com/azimul-kabir/actua/pull/1925))
- Fixed Save by Date and Cover Schedule categories showing as underfunded after budgeting ([#1949](https://github.com/azimul-kabir/actua/pull/1949))
- Fixed budget automations skipping categories with passed targets or amount-less schedules ([#1927](https://github.com/azimul-kabir/actua/pull/1927))
- Fixed schedule posting problems with early, completed, failing or account-less schedules ([#1926](https://github.com/azimul-kabir/actua/pull/1926))
- Fixed SimpleFIN opening balances in some currencies and outages showing as failed links ([#1938](https://github.com/azimul-kabir/actua/pull/1938))
- Fixed Enable Banking downloads ignoring the import pending setting ([#1939](https://github.com/azimul-kabir/actua/pull/1939))
- Fixed empty rows, weekly ranges and averages in custom reports ([#1937](https://github.com/azimul-kabir/actua/pull/1937))
- Fixed stacked custom report bars growing taller than the chart ([#2020](https://github.com/azimul-kabir/actua/pull/2020))
- Fixed Budget Analysis hidden-group and carried-overspending totals ([#1936](https://github.com/azimul-kabir/actua/pull/1936))
- Fixed the Monte Carlo spending floor raising cheaper spending phases ([#1935](https://github.com/azimul-kabir/actua/pull/1935))
- Fixed saved Sankey ranges ignoring a custom month start ([#1964](https://github.com/azimul-kabir/actua/pull/1964))
- Fixed corrupted accented characters when opening exported CSV files in Excel ([#1931](https://github.com/azimul-kabir/actua/pull/1931))
- Fixed notifications showing the original app icon ([#1957](https://github.com/azimul-kabir/actua/pull/1957))
- Fixed empty groups and the Income group showing under Budget filters ([#1984](https://github.com/azimul-kabir/actua/pull/1984), [#1992](https://github.com/azimul-kabir/actua/pull/1992))
- Fixed positive amounts using the accent color when it is turned off ([#1990](https://github.com/azimul-kabir/actua/pull/1990), [#1995](https://github.com/azimul-kabir/actua/pull/1995), [#1996](https://github.com/azimul-kabir/actua/pull/1996))
- Fixed negative bill, schedule, card and loan amounts not showing in red ([#2000](https://github.com/azimul-kabir/actua/pull/2000))
- Fixed Bills Calendar alignment and zero Ready to Budget styling in Plan ([#1998](https://github.com/azimul-kabir/actua/pull/1998), [#2002](https://github.com/azimul-kabir/actua/pull/2002))
- Fixed the Reports tab flashing a title before its dashboard loads ([#2016](https://github.com/azimul-kabir/actua/pull/2016))
- Fixed the Support Actua page pointing to the old location of Supporter extras ([#2044](https://github.com/azimul-kabir/actua/pull/2044))

## [3.0.0] - 2026-12-01

### Added

- Added the new Actua 3.0 app icon, with the previous icon kept as a free Classic icon and its colours as Supporter extras ([#1905](https://github.com/azimul-kabir/actua/pull/1905))
- Added optional emoji icons for categories and accounts ([#1892](https://github.com/azimul-kabir/actua/pull/1892), [#1894](https://github.com/azimul-kabir/actua/pull/1894))
- Added a Lucide icon pack for categories and accounts as a Supporter extra ([#1899](https://github.com/azimul-kabir/actua/pull/1899))
- Added sharing a payment screenshot to Actua to fill in a new transaction, with Chinese payment screens and the paying account suggested ([#1900](https://github.com/azimul-kabir/actua/pull/1900))
- Added dividing a split transaction evenly or by percentage across its lines ([#1914](https://github.com/azimul-kabir/actua/pull/1914))
- Added entering a foreign-currency amount with your own exchange rate from the amount keypad ([#1913](https://github.com/azimul-kabir/actua/pull/1913))
- Added funding progress rings on category balances and the automation type on budget target badges ([#1906](https://github.com/azimul-kabir/actua/pull/1906), [#1908](https://github.com/azimul-kabir/actua/pull/1908))
- Added a regular bottom navigation bar option under Settings → Display ([#1874](https://github.com/azimul-kabir/actua/pull/1874))
- Added custom capture patterns for international bank alerts ([#1890](https://github.com/azimul-kabir/actua/pull/1890))
- Added sorting a category group's categories A to Z or Z to A from its menu in Manage Categories ([#1903](https://github.com/azimul-kabir/actua/pull/1903))
- Added setting a transaction back to Uncategorized while editing ([#1893](https://github.com/azimul-kabir/actua/pull/1893))
- Added the active budget month on Home ([#1872](https://github.com/azimul-kabir/actua/pull/1872))
- Added the steps of an OpenID sign-in to Diagnostics ([#1920](https://github.com/azimul-kabir/actua/pull/1920))

### Changed

- Changed the Budget table to tap Budgeted to edit, Spent for that month's transactions, Balance to move money, or a category name for Details ([#1889](https://github.com/azimul-kabir/actua/pull/1889))
- Changed the Budget table to a compact overview with square edge-to-edge headers, plain category rows and a collapse chevron after group names ([#1869](https://github.com/azimul-kabir/actua/pull/1869), [#1878](https://github.com/azimul-kabir/actua/pull/1878), [#1885](https://github.com/azimul-kabir/actua/pull/1885))
- Changed the defaults for new installs to the edge-to-edge Budget table, the US dollar symbol and the regular bottom navigation bar ([#1880](https://github.com/azimul-kabir/actua/pull/1880))
- Changed goal icons in the Budget table to sit larger inside the balance pill ([#1912](https://github.com/azimul-kabir/actua/pull/1912))

### Fixed

- Fixed OpenID sign-in loading forever in the browser after the provider redirects back ([#1918](https://github.com/azimul-kabir/actua/pull/1918))
- Fixed a crash while scrolling the Budget tab when two groups or categories share a name ([#1858](https://github.com/azimul-kabir/actua/pull/1858))
- Fixed monthly custom reports, Income vs expenses and the Spending trend and Income and spending widgets ignoring a custom month start day ([#1868](https://github.com/azimul-kabir/actua/pull/1868), [#1876](https://github.com/azimul-kabir/actua/pull/1876))
- Fixed Budget group headers scrolling under category rows ([#1910](https://github.com/azimul-kabir/actua/pull/1910))
- Fixed the `account` automation extra being ignored when `text` is sent ([#1902](https://github.com/azimul-kabir/actua/pull/1902))
- Fixed tapping a successful import notification not opening the All accounts register ([#1896](https://github.com/azimul-kabir/actua/pull/1896))
- Fixed supporter widget bars and accented content ignoring the app accent ([#1882](https://github.com/azimul-kabir/actua/pull/1882))

## [2.9.0] - 2026-11-26

### Added

- Added French, German, Italian, Japanese, Russian and Simplified Chinese as app languages, under Settings → Display → Language ([#1734](https://github.com/azimul-kabir/actua/pull/1734), [#1735](https://github.com/azimul-kabir/actua/pull/1735), [#1742](https://github.com/azimul-kabir/actua/pull/1742), [#1743](https://github.com/azimul-kabir/actua/pull/1743), [#1746](https://github.com/azimul-kabir/actua/pull/1746), [#1747](https://github.com/azimul-kabir/actua/pull/1747))
- Added Scan receipt when editing an existing transaction, to attach the photo or also replace its amount, payee and date ([#1754](https://github.com/azimul-kabir/actua/pull/1754))
- Added Create schedule to the transaction selection menu, prefilled from the transaction ([#1790](https://github.com/azimul-kabir/actua/pull/1790))
- Added a What's new card on the first open after an update, in your language ([#1792](https://github.com/azimul-kabir/actua/pull/1792))
- Added an Edge-to-edge groups option to the Budget table view's Display options ([#1836](https://github.com/azimul-kabir/actua/pull/1836))
- Added an optional Sync banks when opening the app setting under Manage → Bank Sync ([#1766](https://github.com/azimul-kabir/actua/pull/1766))
- Added options to leave the payee and notes empty for captured, shared and automation transactions ([#1762](https://github.com/azimul-kabir/actua/pull/1762))
- Added the app lock to widget taps, notifications, the share sheet and Tasker setup, and a Hide widget amounts option ([#1755](https://github.com/azimul-kabir/actua/pull/1755))
- Added trend lines to saved line reports and budget queries and transaction counts to formula reports ([#1784](https://github.com/azimul-kabir/actua/pull/1784), [#1783](https://github.com/azimul-kabir/actua/pull/1783))
- Added a two-ring donut for saved reports grouped by category group ([#1785](https://github.com/azimul-kabir/actua/pull/1785))
- Added the Sankey card's top categories, sort, percentages, group accounts and category layer options ([#1786](https://github.com/azimul-kabir/actua/pull/1786), [#1787](https://github.com/azimul-kabir/actua/pull/1787))
- Added a Custom accent color, ten app icons and a widget style pack for supporters ([#1729](https://github.com/azimul-kabir/actua/pull/1729), [#1730](https://github.com/azimul-kabir/actua/pull/1730), [#1733](https://github.com/azimul-kabir/actua/pull/1733))
- Added an Open Google Play button on the Support page when Google Play can't sell supporter purchases ([#1751](https://github.com/azimul-kabir/actua/pull/1751))

### Changed

- Changed the Sankey card to a layered chart with payee, account and budget layers ([#1789](https://github.com/azimul-kabir/actua/pull/1789))
- Changed the Budget table view to denser rows, equal columns and goal badges on the balance pill ([#1836](https://github.com/azimul-kabir/actua/pull/1836), [#1845](https://github.com/azimul-kabir/actua/pull/1845))
- Changed Edge-to-edge groups to slightly rounded, full-width blocks with row-height group headers ([#1846](https://github.com/azimul-kabir/actua/pull/1846))
- Changed budget balances to green and red by sign, and category status colors to fixed green, amber, gray, red and blue ([#1838](https://github.com/azimul-kabir/actua/pull/1838))
- Changed "Color balances" to "Use accent color", which colors bars, dots and balances with your accent while warnings keep their colors ([#1849](https://github.com/azimul-kabir/actua/pull/1849))
- Changed donut and Sankey report cards to keep their breakdown behind a Show breakdown button, and stacked bar legends to wrap ([#1851](https://github.com/azimul-kabir/actua/pull/1851))
- Changed "Accept transactions from Tasker" to "Accept transactions from automation apps" ([#1757](https://github.com/azimul-kabir/actua/pull/1757))
- Changed GitHub releases to ship one APK, the Google Play build, as `Actua-v<version>.apk` ([#1751](https://github.com/azimul-kabir/actua/pull/1751))
- Changed the Quick Settings tile label from Add transaction to Transaction ([#1725](https://github.com/azimul-kabir/actua/pull/1725))

### Fixed

- Fixed amounts in currencies without decimals (yen, won, rial) being stored at the wrong scale; amounts typed in them before must be entered again ([#1822](https://github.com/azimul-kabir/actua/pull/1822))
- Fixed OFX and QFX amounts with a comma decimal mark importing 100 times too large ([#1828](https://github.com/azimul-kabir/actua/pull/1828))
- Fixed syncing a budget with a very long history failing because the upload was too large ([#1826](https://github.com/azimul-kabir/actua/pull/1826))
- Fixed dashboard widgets from another device not showing, and dashboard page order not matching Actual ([#1824](https://github.com/azimul-kabir/actua/pull/1824))
- Fixed the message shown when the server refuses changes from a device whose clock was ahead ([#1823](https://github.com/azimul-kabir/actua/pull/1823))
- Fixed captured card alerts shaped "Card name, 1234 MERCHANT $12.34" missing the payee and card account ([#1834](https://github.com/azimul-kabir/actua/pull/1834))
- Fixed Move money and Cover overspending opening at zero, and Hold for next month and the To Budget actions to match Actual ([#1776](https://github.com/azimul-kabir/actua/pull/1776), [#1777](https://github.com/azimul-kabir/actua/pull/1777))
- Fixed hidden categories missing from the Move money and Move to a category target lists ([#1778](https://github.com/azimul-kabir/actua/pull/1778))
- Fixed saved Sankey reports in budgeted mode showing spending instead of budget assignments ([#1782](https://github.com/azimul-kabir/actua/pull/1782))
- Fixed the Accounts tab row separator not lining up with the name when type icons are off ([#1781](https://github.com/azimul-kabir/actua/pull/1781))
- Fixed the smallest Quick transaction widget's Expense label wrapping at large font sizes ([#1768](https://github.com/azimul-kabir/actua/pull/1768))
- Fixed the notification status bar icon looking small and faint ([#1765](https://github.com/azimul-kabir/actua/pull/1765))
- Fixed hard-to-read values on Accent-tinted widget tiles with a bright custom accent in dark mode ([#1732](https://github.com/azimul-kabir/actua/pull/1732))

## [2.8.0] - 2026-11-20

### Added

- Added scanned receipt photos to encrypted WebDAV backup and restore ([#1693](https://github.com/azimul-kabir/actua/pull/1693))
- Added a Terms of Service link to Settings → About ([#1664](https://github.com/azimul-kabir/actua/pull/1664))
- Added a confirmation message when you add or remove a budget category or an account from favorites ([#1666](https://github.com/azimul-kabir/actua/pull/1666))
- Added a Row style choice to the Favourite categories and Account balances widget setup: Highlighted (the amount in a pill) or Simple, which keeps names readable on narrow widgets ([#1669](https://github.com/azimul-kabir/actua/pull/1669))
- Added selecting several tags in Manage Tags to hide, show or delete them together ([#1670](https://github.com/azimul-kabir/actua/pull/1670))
- Added an Add transaction tile for Quick Settings ([#1671](https://github.com/azimul-kabir/actua/pull/1671))
- Added previews of every app icon, accent color, Catppuccin theme and widget style to Supporter extras, locked until you support Actua ([#1719](https://github.com/azimul-kabir/actua/pull/1719))

### Changed

- Replaced the F-Droid build with Direct Full, the GitHub APK with receipt scanning and the Supporter extras previews; website purchases are not open yet ([#1697](https://github.com/azimul-kabir/actua/pull/1697))
- Removed the notes badge from the Budget tab's three-dot menu ([#1673](https://github.com/azimul-kabir/actua/pull/1673))
- Changed Back from Support Actua to return to the page you came from ([#1719](https://github.com/azimul-kabir/actua/pull/1719))
- Changed the Favourite categories and Account balances widgets to be placed at 4x3 instead of 2x3 ([#1669](https://github.com/azimul-kabir/actua/pull/1669))

### Fixed

- Fixed transfers from an off-budget account to an on-budget one not letting you pick a category ([#1714](https://github.com/azimul-kabir/actua/pull/1714))
- Fixed the server connection error for an expired or mismatched certificate so it says what is wrong ([#1709](https://github.com/azimul-kabir/actua/pull/1709))
- Fixed slow repeated saves in large budgets ([#1702](https://github.com/azimul-kabir/actua/pull/1702))
- Fixed bulk duplicate, categorize, move and label leaving some transactions changed when one failed ([#1703](https://github.com/azimul-kabir/actua/pull/1703))
- Fixed floating tab bar blur across menus and schedule forms ([#1700](https://github.com/azimul-kabir/actua/pull/1700))
- Fixed supporter status and made locked extras easier to discover ([#1697](https://github.com/azimul-kabir/actua/pull/1697))
- Fixed pauses while reordering categories and accounts ([#1695](https://github.com/azimul-kabir/actua/pull/1695))
- Fixed UI pauses when opening schedules and credit-card statements ([#1694](https://github.com/azimul-kabir/actua/pull/1694))
- Fixed background sync racing with disconnect cleanup ([#1691](https://github.com/azimul-kabir/actua/pull/1691))
- Fixed Home section editing showing an available Greeting toggle for non-supporters ([#1675](https://github.com/azimul-kabir/actua/pull/1675))
- Fixed the greeting's count of transactions to categorize not matching the Budget screen; it now counts this month only ([#1668](https://github.com/azimul-kabir/actua/pull/1668))
- Fixed the Updated line on list widgets taking a row at 2x3; it now shows from 2x4 ([#1669](https://github.com/azimul-kabir/actua/pull/1669))
- Fixed merging two transactions losing the receipt photo kept with the one that is removed ([#1667](https://github.com/azimul-kabir/actua/pull/1667))

## [2.7.0] - 2026-11-14

### Added

- Added Single account and Single category home-screen widgets that fit a 1x1 or 2x1 spot ([#1575](https://github.com/azimul-kabir/actua/pull/1575))
- Added a Spending trend home-screen widget with the last six months of spending ([#1576](https://github.com/azimul-kabir/actua/pull/1576))
- Added an Income and spending home-screen widget with this month's income, spending and savings rate, and the last six months ([#1583](https://github.com/azimul-kabir/actua/pull/1583))
- Added a Report card home-screen widget showing one of your dashboard cards as a single number ([#1584](https://github.com/azimul-kabir/actua/pull/1584))
- Added a last-updated time and a refresh tap to the Favourite categories, Account balances and Upcoming schedules widgets ([#1571](https://github.com/azimul-kabir/actua/pull/1571))
- Added previews and descriptions for the widgets in the launcher's widget picker ([#1572](https://github.com/azimul-kabir/actua/pull/1572))
- Added collapsible Home sections that remember whether you collapsed them ([#1638](https://github.com/azimul-kabir/actua/pull/1638))
- Added an Account type icons switch to the Accounts tab's display options ([#1586](https://github.com/azimul-kabir/actua/pull/1586))
- Added a Blur behind the tab bar switch in Settings → Display; with it off, and below Android 12, the tab bar and Transaction button are opaque ([#1646](https://github.com/azimul-kabir/actua/pull/1646))
- Added more Supporter prices and an optional monthly supporter subscription to Support Actua in the Google Play version ([#1538](https://github.com/azimul-kabir/actua/pull/1538))
- Added a one-time invitation to support Actua after 30 days or 100 added transactions in the Google Play version ([#1540](https://github.com/azimul-kabir/actua/pull/1540))
- Added Supporter extras for Actua Supporters under Settings → Supporter extras in the Google Play version ([#1548](https://github.com/azimul-kabir/actua/pull/1548))
- Added a choice of app icon as a Supporter extra ([#1549](https://github.com/azimul-kabir/actua/pull/1549))
- Added accent colors as a Supporter extra ([#1550](https://github.com/azimul-kabir/actua/pull/1550))
- Added Catppuccin themes (Latte, Frappé, Macchiato and Mocha, with 14 accents) as a Supporter extra ([#1643](https://github.com/azimul-kabir/actua/pull/1643))
- Added home-screen widget styles (Translucent, Solid dark, Solid light and Accent-tinted) as a Supporter extra ([#1551](https://github.com/azimul-kabir/actua/pull/1551))
- Added optional confetti when Ready to budget reaches zero or a reconciliation is finished, as a Supporter extra ([#1560](https://github.com/azimul-kabir/actua/pull/1560))
- Added a once-a-day greeting with a few counts about your budgeting as a Supporter extra, on the start page, Home and Support Actua ([#1636](https://github.com/azimul-kabir/actua/pull/1636))
- Added a one-time request to rate Actua on Google Play after 14 days and 50 added transactions ([#1588](https://github.com/azimul-kabir/actua/pull/1588))

### Changed

- Changed the bottom tab bar and the Transaction button to be translucent, with a blur on Android 12 and newer, and more screens to scroll under the bar ([#1640](https://github.com/azimul-kabir/actua/pull/1640))
- Changed Home's favorite categories and accounts to full rows that follow the Budget display settings, and Recent Activity to show cleared and reconciled marks ([#1638](https://github.com/azimul-kabir/actua/pull/1638))
- Removed the floating Transaction button from the Reports tab ([#1638](https://github.com/azimul-kabir/actua/pull/1638))
- Showed favorite categories as one flat list with the Budget tab's Favorites filter, and all of them on Home instead of the first five ([#1629](https://github.com/azimul-kabir/actua/pull/1629))
- Refreshed the home-screen widgets with tonal tiles and pills, a larger budget figure and bars colored by how spent a category is ([#1566](https://github.com/azimul-kabir/actua/pull/1566))
- Made the home-screen widgets use the space they are given, with one-row and single-figure sizes and up to eight scrolling rows ([#1569](https://github.com/azimul-kabir/actua/pull/1569))
- Improved widget accessibility with TalkBack descriptions, larger tap targets and amounts that fit at large font sizes ([#1570](https://github.com/azimul-kabir/actua/pull/1570))
- Made list widgets place without a setup screen on Android 12 and later, and refreshed their setup screens ([#1573](https://github.com/azimul-kabir/actua/pull/1573))
- Showed an update time on the Budget snapshot widget at 4x4 and larger, and restyled widgets when the theme or language changes ([#1574](https://github.com/azimul-kabir/actua/pull/1574))
- Made a category spent exactly to its budget show the normal bar color on widgets instead of amber ([#1623](https://github.com/azimul-kabir/actua/pull/1623))
- Slimmed the Ready to Budget card in the Plan view to a single row ([#1562](https://github.com/azimul-kabir/actua/pull/1562))
- Made Budget, Accounts, Transactions and other screens load their data in the background, so edits and syncs no longer stall them ([#1619](https://github.com/azimul-kabir/actua/pull/1619))
- Expanded the demo budget with a second credit card, a car loan and a student loan, a Debt group and more accounts, payees and schedules ([#1631](https://github.com/azimul-kabir/actua/pull/1631))

### Fixed

- Fixed the budget keypads ignoring the Conventional amount entry setting ([#1656](https://github.com/azimul-kabir/actua/pull/1656))
- Fixed Settings and other tabs losing your place when you go back or switch tabs ([#1655](https://github.com/azimul-kabir/actua/pull/1655))
- Fixed the Transactions tab's Hide reconciled transactions switch doing nothing ([#1633](https://github.com/azimul-kabir/actua/pull/1633))
- Fixed a favorite category opening a same-named category in another group ([#1628](https://github.com/azimul-kabir/actua/pull/1628))
- Fixed dates being written in native digits on Arabic, Persian, Bengali and similar device languages ([#1612](https://github.com/azimul-kabir/actua/pull/1612))

## [2.6.0] - 2026-11-10

### Added

- Added a notice when a budget can’t be opened, with options to try again, re-download it, restore a backup or delete it ([#1523](https://github.com/azimul-kabir/actua/pull/1523))
- Added remembering the “Mark as cleared” choice for each budget on Import and Review captured, including Import from capture notifications ([#1532](https://github.com/azimul-kabir/actua/pull/1532))

### Fixed

- Fixed dashboard cards and reports that exclude a category by name leaving out transactions without a category ([#1533](https://github.com/azimul-kabir/actua/pull/1533))
- Fixed the year-to-date dashboard cards leaving out transactions whose payee is an account but that aren’t linked transfers ([#1531](https://github.com/azimul-kabir/actua/pull/1531))
- Fixed a failed budget download or import being able to delete the budget it replaced, or lose its latest changes ([#1530](https://github.com/azimul-kabir/actua/pull/1530))
- Fixed plain HTTP being allowed to public server addresses starting with “fc” or “fd”, which could send your password unencrypted ([#1527](https://github.com/azimul-kabir/actua/pull/1527))
- Fixed goal templates losing a cent, for example a 19.99 template budgeting 19.98 ([#1525](https://github.com/azimul-kabir/actua/pull/1525))
- Fixed restoring a backup while a sync or scheduled backup was running, which could corrupt the budget ([#1524](https://github.com/azimul-kabir/actua/pull/1524))
- Fixed server-backed budgets, with their unsynced changes and local backups, being deleted when they failed to open ([#1522](https://github.com/azimul-kabir/actua/pull/1522))

## [2.5.3] - 2026-11-07

### Fixed

- Fixed Scan receipt failing with a NullPointerException in the Google Play build ([#1506](https://github.com/azimul-kabir/actua/pull/1506))
- Fixed WebDAV backup errors pointing at the wrong problem: a rename refused behind a reverse proxy, an HTTPS address on a plain HTTP port, and a 405 at the server root now explain what to change ([#1504](https://github.com/azimul-kabir/actua/pull/1504))

## [2.5.2] - 2026-11-07

### Changed

- Redesigned the Scan receipt chooser, and moved Paste next to Done on the amount keypad in place of its Scan link ([#1497](https://github.com/azimul-kabir/actua/pull/1497))

### Fixed

- Fixed the #tag suggestions in Add transaction getting stuck on the first tags; they are now a scrollable row ([#1498](https://github.com/azimul-kabir/actua/pull/1498))

## [2.5.1] - 2026-11-07

### Added

- Added Spanish as a display language ([#1447](https://github.com/azimul-kabir/actua/pull/1447)) — thanks to [@stuffsearcher](https://github.com/stuffsearcher)

### Changed

- Made receipt scanning load photos more safely, and a failed scan now names its error and appears in Diagnostics ([#1486](https://github.com/azimul-kabir/actua/pull/1486))
- The privacy policy now says that receipt scanning's Google ML Kit may send technical diagnostics to Google ([#1482](https://github.com/azimul-kabir/actua/pull/1482))

### Fixed

- Fixed Scan receipt failing with "Could not read that image" on every photo ([#1493](https://github.com/azimul-kabir/actua/pull/1493))
- Fixed the Credit Cards screen hiding an unpaid statement that is past its due date ([#1491](https://github.com/azimul-kabir/actua/pull/1491))
- Fixed the Credit Cards screen showing open-cycle spending as due ([#1489](https://github.com/azimul-kabir/actua/pull/1489))

## [2.5.0] - 2026-11-05

### Added

- Added a running total for a category's transactions when the list is filtered to that category ([#1478](https://github.com/azimul-kabir/actua/pull/1478))
- Added an optional folder for kept receipt photos, for example on an SD card or in a synced folder ([#1477](https://github.com/azimul-kabir/actua/pull/1477))
- Added keeping a scanned receipt's photo with its transaction, on this device only and never synced or backed up ([#1476](https://github.com/azimul-kabir/actua/pull/1476))
- Added a full APK to GitHub releases, `Actua-v<version>-full.apk`, with the Google Play version's features ([#1473](https://github.com/azimul-kabir/actua/pull/1473))
- Added offering a scanned receipt's tax and items as split lines in the Google Play version ([#1474](https://github.com/azimul-kabir/actua/pull/1474))
- Added scanning a receipt photo to fill in the payee, date and total of a new transaction, in the Google Play version ([#1471](https://github.com/azimul-kabir/actua/pull/1471))
- Added a setting to start new transactions with the date of the last one added ([#1468](https://github.com/azimul-kabir/actua/pull/1468))
- Added a Bills calendar option for the bottom bar, within the existing limit of five tabs ([#1467](https://github.com/azimul-kabir/actua/pull/1467))
- Added a Paste button to the amount keypad that fills the amount from the clipboard ([#1451](https://github.com/azimul-kabir/actua/pull/1451))
- Added a Clear button, with Undo, to the amount keypad ([#1453](https://github.com/azimul-kabir/actua/pull/1453))
- Added encrypted backup to a WebDAV server such as Nextcloud, ownCloud or a NAS, with manual backup, list and restore ([#1455](https://github.com/azimul-kabir/actua/pull/1455))
- Added automatic uploads of each backup to the WebDAV server, retried when they fail ([#1457](https://github.com/azimul-kabir/actua/pull/1457))
- Added restoring a backup from a WebDAV server on a fresh install, from the no-budget screen and Connection and Data ([#1459](https://github.com/azimul-kabir/actua/pull/1459))

### Changed

- The new transaction form no longer opens the account picker when added from inside an account, or the category picker when the payee already filled it in ([#1470](https://github.com/azimul-kabir/actua/pull/1470))

### Fixed

- Fixed the transaction amount keypad ignoring negative signs: a leading − makes the first number negative and a negative result flips expense and income ([#1469](https://github.com/azimul-kabir/actua/pull/1469))
- Fixed the keyboard covering the field being edited in Review captured ([#1449](https://github.com/azimul-kabir/actua/pull/1449))
- Fixed the amount and cursor disappearing in the transaction form when a long amount or calculation is entered ([#1438](https://github.com/azimul-kabir/actua/pull/1438))
- Fixed a credit card's due date reading as if it belonged to the current cycle when it is for the last statement ([#1439](https://github.com/azimul-kabir/actua/pull/1439))
- Fixed the tag suggestion popup staying open after choosing a tag in a transaction's notes ([#1450](https://github.com/azimul-kabir/actua/pull/1450))

## [2.4.0] - 2026-11-02

### Added

- Added viewing custom reports that split by tags, synced from Actual, with their tag selection ([#1427](https://github.com/azimul-kabir/actua/pull/1427))
- Added renaming a budget from Connection settings, including its name on the Actual server ([#1404](https://github.com/azimul-kabir/actua/pull/1404))
- Added the Norwegian krone, Tanzanian shilling and South African rand to the currency list, and the Swiss franc now shows as CHF ([#1430](https://github.com/azimul-kabir/actua/pull/1430))
- Added Make one-time schedule in the editor of a future-dated transaction, which turns it into a schedule that posts it on its date ([#1403](https://github.com/azimul-kabir/actua/pull/1403))
- Added exporting a report widget's data table to CSV from its full-screen view ([#1402](https://github.com/azimul-kabir/actua/pull/1402))
- Added support for the zero-based y-axis option on Balance Forecast widgets set up in Actual ([#1431](https://github.com/azimul-kabir/actua/pull/1431))
- Added recovering a budget whose encryption password was changed in Actual, by entering the new password and re-downloading it ([#1401](https://github.com/azimul-kabir/actua/pull/1401))
- Added Fund goal from To Budget to a category's actions, which budgets the rest of an underfunded goal up to what is left to budget ([#1433](https://github.com/azimul-kabir/actua/pull/1433))
- Added Back up and re-download in Connection settings to recover a budget whose server sync was reset ([#1400](https://github.com/azimul-kabir/actua/pull/1400))
- Added hiding reconciled transactions in the All Accounts list, kept in sync with Actual ([#1432](https://github.com/azimul-kabir/actua/pull/1432))
- Added adding categories to the income group in Manage Categories ([#1398](https://github.com/azimul-kabir/actua/pull/1398))

### Changed

- Changed Disconnect to also end the session on the Actual server ([#1428](https://github.com/azimul-kabir/actua/pull/1428))
- Changed sync to keep changes for tables or columns Actua doesn't know yet, so a newer Actual can still read them ([#1420](https://github.com/azimul-kabir/actua/pull/1420))

### Fixed

- Fixed learning a payee's category creating a duplicate rule when a "payee is one of" rule already sets it ([#1429](https://github.com/azimul-kabir/actua/pull/1429))
- Fixed downloading a server budget replacing a different budget on the phone that shared its internal id ([#1419](https://github.com/azimul-kabir/actua/pull/1419))
- Fixed rule formulas to read and return everyday amounts instead of cents, matching Actual 26.11 ([#1423](https://github.com/azimul-kabir/actua/pull/1423))
- Fixed `#template schedule` underfunding a category when a schedule repeats every N days or weeks and N spans more than a month ([#1424](https://github.com/azimul-kabir/actua/pull/1424))
- Fixed a new or edited weekly schedule skipping a weekend date that moves to the next weekday ([#1425](https://github.com/azimul-kabir/actua/pull/1425))
- Fixed a scheduled transaction that posts automatically not being posted until the next day when its schedule is created or edited after today's run ([#1426](https://github.com/azimul-kabir/actua/pull/1426))

## [2.3.0] - 2026-10-29

### Added

- Added exporting the transactions a filter or search shows, and all Global Search matches, to CSV ([#1389](https://github.com/azimul-kabir/actua/pull/1389))
- Added an optional app lock that asks for biometrics or the device PIN to open Actua, with a relock timeout ([#1388](https://github.com/azimul-kabir/actua/pull/1388))
- Added Export to CSV in an account's register menu ([#1387](https://github.com/azimul-kabir/actua/pull/1387))
- Added opening bank statement files shared from other apps directly in the transaction importer ([#1386](https://github.com/azimul-kabir/actua/pull/1386))
- Added a Privacy setting to hide Actua's contents in the recents screen and block screenshots ([#1385](https://github.com/azimul-kabir/actua/pull/1385))
- Added per-budget Pluggy.ai credentials and an editor for each linked account's bank sync field mappings ([#1332](https://github.com/azimul-kabir/actua/pull/1332))
- Added Pluggy.ai and Akahu bank sync, Enable Banking as a regular provider, and per-account sync settings in Manage Bank Sync ([#1331](https://github.com/azimul-kabir/actua/pull/1331))
- Added a Month note entry to the Budget menu to view and edit the selected month's note ([#1330](https://github.com/azimul-kabir/actua/pull/1330))
- Added biweekly, semi-monthly and weekly payment schedules for loan tracking ([#1326](https://github.com/azimul-kabir/actua/pull/1326))

### Changed

- Changed the Budget dropdown menu to include row icons and prominently show the active budget name on the switch row ([#1328](https://github.com/azimul-kabir/actua/pull/1328))

## [2.2.1] - 2026-10-26

### Changed

- Changed Budget display options to always show all sections expanded in a scrollable sheet ([#1321](https://github.com/azimul-kabir/actua/pull/1321))

### Fixed

- Fixed the Budget table stacked balance column keeping extra width when goal icons are turned off ([#1318](https://github.com/azimul-kabir/actua/pull/1318))
- Fixed OpenID sign-in failing immediately with a closed listener when the browser opens ([#1320](https://github.com/azimul-kabir/actua/pull/1320))

## [2.2.0] - 2026-10-25

### Added

- Added a Switch budget row to the Budget menu ([#1316](https://github.com/azimul-kabir/actua/pull/1316))
- Added a Show goal icons option in the Budget menu to hide the target icons on balance pills in the table and plan views ([#1311](https://github.com/azimul-kabir/actua/pull/1311))
- Added a holiday list in Settings > Budget that the working-day month start and weekend-skipping schedules skip ([#1299](https://github.com/azimul-kabir/actua/pull/1299))
- Added posting a weekend-skipping schedule on the due date shown for your weekend days ([#1298](https://github.com/azimul-kabir/actua/pull/1298))
- Added showing weekend-skipping schedules on your chosen weekend days in Settings > Budget ([#1295](https://github.com/azimul-kabir/actua/pull/1295))
- Added weekend days and a previous or next working day option for the month start day in Settings > Budget ([#1294](https://github.com/azimul-kabir/actua/pull/1294))
- Added the target funding icon to balance pills in the Budget table view ([#1289](https://github.com/azimul-kabir/actua/pull/1289))

### Changed

- Changed the budget type in Settings > Budget to ask for confirmation first, and moved the budget picker from Manage to the Budget menu ([#1316](https://github.com/azimul-kabir/actua/pull/1316))
- Changed the Budget menu to a short list plus a collapsible Display options sheet with a new Show status dots switch, moved Copy last month's budget to the Add to budget sheet, and moved Manage Categories into the menu ([#1314](https://github.com/azimul-kabir/actua/pull/1314))

### Fixed

- Fixed the Summary and Cash Flow cards ignoring the month start day when their time frame is last month or a sliding window ([#1309](https://github.com/azimul-kabir/actua/pull/1309))
- Fixed the Cash Flow chart's month labels not sitting under their bars ([#1308](https://github.com/azimul-kabir/actua/pull/1308))
- Fixed the weekend days description in Settings > Budget saying holidays are not considered ([#1307](https://github.com/azimul-kabir/actua/pull/1307))
- Fixed the Sankey card ignoring the month start day when its time frame is the current month, last month or a sliding window ([#1292](https://github.com/azimul-kabir/actua/pull/1292))
- Fixed OpenID sign-in hanging in the browser when it opened an idle connection to Actua first ([#1285](https://github.com/azimul-kabir/actua/pull/1285))
- Fixed goal categories ignoring the Goal in progress and Goal reached status colors on the dot and balance pill ([#1288](https://github.com/azimul-kabir/actua/pull/1288))

## [2.1.0] - 2026-10-23

### Added

- Budget balance pills show how far a goal, save-by-date or cover-schedule target is funded: not started, in progress, reached or funded past it ([#1281](https://github.com/azimul-kabir/actua/pull/1281))
- Budget balance pills are now fully rounded and show an icon when the category has a target ([#1280](https://github.com/azimul-kabir/actua/pull/1280))
- Sankey card defaults to the last 6 pay periods when a Home summary start day is set, on this device only ([#1273](https://github.com/azimul-kabir/actua/pull/1273))
- Summary and Cash Flow cards default to the current pay period when a Home summary start day is set, on this device only ([#1272](https://github.com/azimul-kabir/actua/pull/1272))
- Custom report month presets (This month, Last month, Last N months) follow the Home summary start day, so pay-period pie charts work on this device ([#1270](https://github.com/azimul-kabir/actua/pull/1270))
- The floating tab bar slides away while you scroll down and comes back when you scroll up, with a Hide tab bar while scrolling switch in Settings > Display ([#1269](https://github.com/azimul-kabir/actua/pull/1269))
- Loan card shows the paired category's monthly target and lets you skip it for a month, so budget template runs leave that loan category alone ([#1263](https://github.com/azimul-kabir/actua/pull/1263))
- Payoff planner on loan accounts with a burndown chart, plus a total-paid figure on the loan card ([#1262](https://github.com/azimul-kabir/actua/pull/1262))
- Record loan payments from the loan card, split into interest, escrow and a categorized transfer, and pair a loan with a budget category ([#1258](https://github.com/azimul-kabir/actua/pull/1258))
- Loan accounts now show a loan card with payoff progress, payment schedule and projected payoff ([#1257](https://github.com/azimul-kabir/actua/pull/1257))
- Loans screen now shows each loan's projected payoff month ([#1256](https://github.com/azimul-kabir/actua/pull/1256))
- Loans screen in Settings to track a loan account's balance, interest rate, payment and payoff progress ([#1255](https://github.com/azimul-kabir/actua/pull/1255))
- Pay statement button on credit cards that opens a prefilled transfer for the amount due ([#1247](https://github.com/azimul-kabir/actua/pull/1247))
- Credit card billing cycle card now separates the last statement from the current cycle and shows previous-cycle spend and credit utilization ([#1245](https://github.com/azimul-kabir/actua/pull/1245))
- Brazilian Portuguese (pt-BR) translation of demo budget strings ([#1242](https://github.com/azimul-kabir/actua/pull/1242)) — thanks to [@edurbs](https://github.com/edurbs)
- Brazilian Portuguese (pt-BR) translation of connection and transaction import strings ([#1239](https://github.com/azimul-kabir/actua/pull/1239)) — thanks to [@edurbs](https://github.com/edurbs)
- Brazilian Portuguese (pt-BR) translation of financial settings strings ([#1237](https://github.com/azimul-kabir/actua/pull/1237)) — thanks to [@edurbs](https://github.com/edurbs)
- Brazilian Portuguese (pt-BR) translation of core settings strings ([#1235](https://github.com/azimul-kabir/actua/pull/1235)) — thanks to [@edurbs](https://github.com/edurbs)
- Brazilian Portuguese (pt-BR) translation of transaction entry, list, tags and reconciliation strings ([#1233](https://github.com/azimul-kabir/actua/pull/1233)) — thanks to [@edurbs](https://github.com/edurbs)
- Brazilian Portuguese (pt-BR) translation of widget, disconnect and notification strings ([#1231](https://github.com/azimul-kabir/actua/pull/1231)) — thanks to [@edurbs](https://github.com/edurbs)
- Brazilian Portuguese (pt-BR) translation with in-app language selection for navigation, Home, Budget, widgets and shortcuts ([#1227](https://github.com/azimul-kabir/actua/pull/1227)) — thanks to [@edurbs](https://github.com/edurbs)

### Fixed

- Fixed Accounts tab section and group headers showing a full-width square press highlight instead of a rounded one ([#1267](https://github.com/azimul-kabir/actua/pull/1267))
- Transfers that carry a budget category now show that category instead of "Transfer" in the transaction list and details ([#1260](https://github.com/azimul-kabir/actua/pull/1260))

### Changed

- The month start day setting moved from Customize Home to Settings > Budget ([#1275](https://github.com/azimul-kabir/actua/pull/1275))
- The bottom tab bar is now a floating pill, keeping your tab order, the Add tab and the labels setting ([#1265](https://github.com/azimul-kabir/actua/pull/1265))

## [2.0.0] - 2026-10-19

### Added

- Collapsible account groups in Accounts tab, flat favorites list, and section-scoped account reordering across groups ([#1193](https://github.com/azimul-kabir/actua/pull/1193))
- In-place edit mode for account reordering and group management in the Accounts tab ([#1191](https://github.com/azimul-kabir/actua/pull/1191))
- Optional Google Drive backup and restore with client-side authenticated encryption ([#1183](https://github.com/azimul-kabir/actua/pull/1183))
- Support creating, importing, managing, and uploading standalone on-device budgets without a server ([#1182](https://github.com/azimul-kabir/actua/pull/1182))
- Preserve standalone budgets on server disconnect and process schedules locally ([#1176](https://github.com/azimul-kabir/actua/pull/1176))
- Enable custom pay cycle period on the Accounts monthly summary ([#1175](https://github.com/azimul-kabir/actua/pull/1175))
- Add custom report builder and dashboard card authoring with page management ([#1163](https://github.com/azimul-kabir/actua/pull/1163))
- Support category group deletion with target reassignment in Manage Categories ([#1162](https://github.com/azimul-kabir/actua/pull/1162))
- Allow switching budget type between Envelope and Tracking under Budget Settings ([#1161](https://github.com/azimul-kabir/actua/pull/1161))
- Support OFX, QFX, QIF, and CAMT.053 bank statement file imports with stable ID deduplication ([#1159](https://github.com/azimul-kabir/actua/pull/1159))
- Add UI for creating, renaming, reordering, and assigning custom account groups ([#1158](https://github.com/azimul-kabir/actua/pull/1158))
- Allow split rule formulas to access parent transaction fields ([#1157](https://github.com/azimul-kabir/actua/pull/1157))
- Add 'Apply rule now' bulk execution and live matching preview to rules ([#1156](https://github.com/azimul-kabir/actua/pull/1156))
- Support transfer lines in split transactions ([#1155](https://github.com/azimul-kabir/actua/pull/1155))
- Added an optional one-time "Support Actua" purchase in the Play Store build ([#599](https://github.com/azimul-kabir/actua/pull/599))

### Changed

- Reports header buttons now sit in the same tonal pill as Budget and Accounts ([#1214](https://github.com/azimul-kabir/actua/pull/1214))
- Budget display options now use the same switches as the Accounts menu ([#1212](https://github.com/azimul-kabir/actua/pull/1212))
- Budget table amount columns now fit their content with one shared amount size, so names have more room ([#1209](https://github.com/azimul-kabir/actua/pull/1209))
- Relicensed Actua to GNU General Public License v3.0 ([#1202](https://github.com/azimul-kabir/actua/pull/1202))
- Simplified report card headers with title-tap expansion and consolidated card management ([#1185](https://github.com/azimul-kabir/actua/pull/1185))

### Fixed

- Fixed the account transactions overflow menu showing checkboxes instead of switches ([#1216](https://github.com/azimul-kabir/actua/pull/1216))
- Fixed category details showing no recent transactions after filtering the Transactions tab ([#1211](https://github.com/azimul-kabir/actua/pull/1211))
- Fixed UI freezes and ANRs during remote budget download and open by deferring modal blocking and removing main-thread report computations ([#1206](https://github.com/azimul-kabir/actua/pull/1206))
- Fixed Google Drive authorization failure by configuring registered OAuth client ID and custom client ID preference ([#1195](https://github.com/azimul-kabir/actua/pull/1195))
- Fixed group dropdown in Add account dialog displaying group ID instead of group name ([#1189](https://github.com/azimul-kabir/actua/pull/1189))
- Suppress server session expired banner when viewing standalone local budgets ([#1181](https://github.com/azimul-kabir/actua/pull/1181))
- Prevent silent deletion of unreadable standalone budgets during repository recovery ([#1180](https://github.com/azimul-kabir/actua/pull/1180))
- Fixed missing bottom padding at the end of the Reports tab ([#1174](https://github.com/azimul-kabir/actua/pull/1174))
- Fixed group header padding and spacing between grouped and ungrouped accounts ([#1172](https://github.com/azimul-kabir/actua/pull/1172))
- Fixed a crash when opening the manage account groups sheet from Reorder Accounts ([#1165](https://github.com/azimul-kabir/actua/pull/1165))

## [1.9.0] - 2026-10-17

### Added

- Report cards open a full-screen view with a larger chart, a view-only time range and a data table ([#1136](https://github.com/azimul-kabir/actua/pull/1136))
- Budget Analysis shows budgeted, spent and overspending bars with a balance line, and Monte Carlo shows shaded outcome ranges around the median ([#1135](https://github.com/azimul-kabir/actua/pull/1135))
- Sankey reports draw names and shares inside the bars, and tapping a node or flow opens its transactions ([#1134](https://github.com/azimul-kabir/actua/pull/1134))
- Calendar report gains month swipe, per-day bars with today highlighted and a long-press category breakdown ([#1133](https://github.com/azimul-kabir/actua/pull/1133))
- Donut reports gain slice gaps, one-tap slice drill-down, long-press focus and an "Other" slice for more than 12 categories ([#1132](https://github.com/azimul-kabir/actua/pull/1132))
- Net Worth, Age of Money, Balance Forecast and Crossover use smooth line charts with value and month labels, a drag tooltip and View transactions on Net Worth months ([#1129](https://github.com/azimul-kabir/actua/pull/1129))
- Tapping an Income/Expense or Cash Flow bar opens that month's transactions in the drill-down sheet ([#1128](https://github.com/azimul-kabir/actua/pull/1128))
- Drill-down transaction sheet in Reports with search, sorting, full register viewing and tap-to-edit ([#1125](https://github.com/azimul-kabir/actua/pull/1125))
- Rules can now split a transaction across categories with fixed, percent or remainder amounts ([#1122](https://github.com/azimul-kabir/actua/pull/1122))

### Changed

- Pop-up messages such as "No network" and "Merged transactions" now use the app's own colours and rounded style instead of a black bar ([#1139](https://github.com/azimul-kabir/actua/pull/1139))
- Reports animate in (unless system animations are off), use one green/red colour language across cards, and read better with TalkBack and at large font sizes ([#1137](https://github.com/azimul-kabir/actua/pull/1137))
- Reports dashboard widgets move their title and headline metrics into unified card headers ([#1126](https://github.com/azimul-kabir/actua/pull/1126))

### Fixed

- Budget overview card lines up To budget with Budgeted, Spent and Balance ([#1141](https://github.com/azimul-kabir/actua/pull/1141))
- Line chart axis labels show whole units and month labels no longer overlap ([#1131](https://github.com/azimul-kabir/actua/pull/1131))
- Tapping a day in the Calendar report opens its transactions directly instead of only selecting it ([#1123](https://github.com/azimul-kabir/actua/pull/1123))

## [1.8.1] - 2026-10-15

### Added

- A Budget display option to show balances as plain amounts instead of on pills ([#1091](https://github.com/azimul-kabir/actua/pull/1091))

### Fixed

- Captured, shared and Tasker transactions keep the payee's original case ([#1093](https://github.com/azimul-kabir/actua/pull/1093))
- Budget table view category amounts stay on one line instead of being cut off at large text sizes ([#1089](https://github.com/azimul-kabir/actua/pull/1089))
- Budget table view amounts no longer get cut off in the overview and group totals on narrow screens or large text ([#1087](https://github.com/azimul-kabir/actua/pull/1087))
- Status and navigation bar icons follow the app's Light or Dark appearance instead of the device's ([#1086](https://github.com/azimul-kabir/actua/pull/1086))
- The Tasker action reads the amount's number even with currency prefixes like "Rs." or a doubled minus sign ([#1081](https://github.com/azimul-kabir/actua/pull/1081))
- The splash screen follows the device's dark mode instead of always being white ([#1079](https://github.com/azimul-kabir/actua/pull/1079))
- Rejected captured transactions no longer come back in Review captured ([#1077](https://github.com/azimul-kabir/actua/pull/1077))
- A Tasker action whose amount variable wasn't set now says which variable was missing ([#1075](https://github.com/azimul-kabir/actua/pull/1075))
- Captured alerts from a card named "Credit" are no longer imported as income ([#1074](https://github.com/azimul-kabir/actua/pull/1074))

## [1.8.0] - 2026-10-13

### Added

- Transactions added by bank sync are marked as new on their account until you view it ([#1069](https://github.com/azimul-kabir/actua/pull/1069))
- A Review captured launcher shortcut, and the Accounts tab icon counts waiting captures from any tab ([#1068](https://github.com/azimul-kabir/actua/pull/1068))
- Captured transactions can use a default account, and Review captured sets an account for all rows at once ([#1067](https://github.com/azimul-kabir/actua/pull/1067))
- Optional reminders before scheduled transactions are due ([#1055](https://github.com/azimul-kabir/actua/pull/1055))
- Currency symbols can go after the amount, with or without a space, as in Actual ([#1054](https://github.com/azimul-kabir/actua/pull/1054))
- The Accounts tab shows how many captured transactions are waiting, and opens them on their own review page ([#1052](https://github.com/azimul-kabir/actua/pull/1052))
- Captured transactions can post a notification to review them or import them with one tap ([#1049](https://github.com/azimul-kabir/actua/pull/1049))
- Captured transactions start with the account you last chose for the same card or app ([#1048](https://github.com/azimul-kabir/actua/pull/1048))
- The Tasker plugin form lets you pick the account from a list ([#1043](https://github.com/azimul-kabir/actua/pull/1043))
- A Tasker plugin action, Queue transaction, sends transactions to the review queue from a ready-made form ([#1041](https://github.com/azimul-kabir/actua/pull/1041))
- The amount keypad has multiply, divide and equals keys ([#1039](https://github.com/azimul-kabir/actua/pull/1039))
- Captured transactions each have their own account, so a queue for several accounts imports in one go ([#1038](https://github.com/azimul-kabir/actua/pull/1038))
- Make transfer links two selected transactions in different accounts as one transfer, as in Actual ([#1036](https://github.com/azimul-kabir/actua/pull/1036))
- The import screen shows why the last Tasker broadcast was ignored ([#1035](https://github.com/azimul-kabir/actua/pull/1035))

### Changed

- The demo budget has a year of everyday activity and a fuller Reports dashboard ([#1057](https://github.com/azimul-kabir/actua/pull/1057))
- Tasker's `account` extra now selects an account by its exact name, not only by digits in the name ([#1034](https://github.com/azimul-kabir/actua/pull/1034))
- Updated Actua and developer website, support email and Discord links ([#1030](https://github.com/azimul-kabir/actua/pull/1030))

### Fixed

- The pending-capture badge now updates after clearing captures on Android 9 and 10 ([#1063](https://github.com/azimul-kabir/actua/pull/1063))
- Android 17 asks for Nearby devices access only when the server is on a local network, and the Connection screen explains why ([#1061](https://github.com/azimul-kabir/actua/pull/1061))
- Resetting the demo budget no longer duplicates its transactions as Uncategorized ([#1059](https://github.com/azimul-kabir/actua/pull/1059))
- Captured alerts name the merchant or sender as payee, not the wallet or account the money moved through ([#1047](https://github.com/azimul-kabir/actua/pull/1047))

## [1.7.0] - 2026-10-09

### Added

- A Diagnostics page in About lets you copy, save or email a privacy-safe report of recent app activity, including crashes and errors ([#1020](https://github.com/azimul-kabir/actua/pull/1020))
- Reconciling a bank-synced account offers "Use last synced total" ([#1000](https://github.com/azimul-kabir/actua/pull/1000))
- Reconciling shows when the account was last reconciled, and locking records the time for Actual too ([#999](https://github.com/azimul-kabir/actua/pull/999))
- Account groups in the Accounts list show their total balance ([#925](https://github.com/azimul-kabir/actua/pull/925))
- Budget actions from Actual: set budgets to a 3, 6 or 12-month average, copy one category's last month or copy it to the rest of the year, and hold income automatically ([#917](https://github.com/azimul-kabir/actua/pull/917))
- Moving or covering budget money adds a "Reassigned …" line to the month's notes, as Actual does ([#915](https://github.com/azimul-kabir/actua/pull/915))
- The payee picker suggests your favorite and most-used payees first ([#904](https://github.com/azimul-kabir/actua/pull/904))
- Manage payees: rename, merge, delete, favorite and turn category learning on or off ([#903](https://github.com/azimul-kabir/actua/pull/903))
- Categorising a payee's transactions creates or updates its category rule, as Actual's category learning does ([#901](https://github.com/azimul-kabir/actua/pull/901))

### Changed

- Imported payee names are title-cased and imported transactions are marked cleared by default, as in Actual ([#1018](https://github.com/azimul-kabir/actua/pull/1018))
- Every #tag in notes shows as a chip, and tags created from notes no longer get a default color ([#991](https://github.com/azimul-kabir/actua/pull/991))
- Currency, number and date formats, decimal places and balance hiding follow the budget's Actual settings unless set on the device ([#979](https://github.com/azimul-kabir/actua/pull/979))

### Fixed

- Importing a statement updates matching transactions entered within a week instead of adding duplicates, as Actual does ([#1019](https://github.com/azimul-kabir/actua/pull/1019))
- Imports are saved all at once, keep the bank's order, and create both sides of a transfer a rule sets, as in Actual ([#1017](https://github.com/azimul-kabir/actua/pull/1017))
- Bank sync follows each account's sync settings from Actual, such as skipping pending transactions or custom field mappings ([#1016](https://github.com/azimul-kabir/actua/pull/1016))
- Unlinking a bank account clears its synced balance and removes an unused GoCardless connection from the server, as in Actual ([#1015](https://github.com/azimul-kabir/actua/pull/1015))
- SimpleFIN accounts linked in Actua are included in Actual's "Sync all", and linked banks keep their name ([#1014](https://github.com/azimul-kabir/actua/pull/1014))
- A newly linked bank account starts from the bank's balance, and later syncs keep the last synced balance, as in Actual ([#1013](https://github.com/azimul-kabir/actua/pull/1013))
- Bank sync imports transactions without a bank id, keeps blank payees empty and stops turning `#` in bank notes into tags, as Actual does ([#1012](https://github.com/azimul-kabir/actua/pull/1012))
- Bank sync clears a pending transaction once the bank books it, as Actual does ([#1011](https://github.com/azimul-kabir/actua/pull/1011))
- Reconciliation adjustments run through your rules, as in Actual ([#998](https://github.com/azimul-kabir/actua/pull/998))
- Reconciled transactions show a lock and can be unlocked after a confirmation, as in Actual ([#997](https://github.com/azimul-kabir/actua/pull/997))
- Tags match like Actual: `###tag` isn't a tag, and tag views and report filters are case-sensitive ([#990](https://github.com/azimul-kabir/actua/pull/990))
- Renaming a tag also renames it in split-line notes ([#989](https://github.com/azimul-kabir/actua/pull/989))
- Re-creating a deleted tag brings it back instead of creating a duplicate that stopped Actual from syncing ([#988](https://github.com/azimul-kabir/actua/pull/988))
- Amounts with hidden decimals round to the nearest whole unit like Actual instead of dropping the cents ([#978](https://github.com/azimul-kabir/actua/pull/978))
- Budgets in Japanese yen, Korean won or Iranian rial show and accept whole amounts like Actual instead of amounts 100 times too small ([#977](https://github.com/azimul-kabir/actua/pull/977))
- Balance Forecast widgets set to the tracking budget project budgeted income and expenses, as Actual does ([#970](https://github.com/azimul-kabir/actua/pull/970))
- Markdown dashboard widgets show formatted text instead of Markdown syntax ([#969](https://github.com/azimul-kabir/actua/pull/969))
- Budget Analysis counts visible categories in hidden groups and handles unsupported filters as Actual does ([#968](https://github.com/azimul-kabir/actua/pull/968))
- The Age of Money chart follows its daily, weekly or monthly setting ([#967](https://github.com/azimul-kabir/actua/pull/967))
- Saved reports' All time range includes future-dated transactions, and averages start at the first transaction ([#966](https://github.com/azimul-kabir/actua/pull/966))
- Weekly reports and the report calendar start on the budget's first day of the week ([#965](https://github.com/azimul-kabir/actua/pull/965))
- Saved reports follow their sort, show-empty and trim-intervals settings, and chart the whole date range ([#964](https://github.com/azimul-kabir/actua/pull/964))
- Saved reports group off-budget and payee-less transactions as Actual does ([#963](https://github.com/azimul-kabir/actua/pull/963))
- Sankey reports net refunds against their category and leave out uncategorized transactions, as Actual does ([#962](https://github.com/azimul-kabir/actua/pull/962))
- A dashboard widget for a deleted custom report says so instead of showing other totals ([#961](https://github.com/azimul-kabir/actua/pull/961))
- Dashboard report widgets use Actual's default and quarter date ranges ([#960](https://github.com/azimul-kabir/actua/pull/960))
- Editing a schedule can no longer give it another schedule's name ([#943](https://github.com/azimul-kabir/actua/pull/943))
- Schedules use the budget-wide upcoming length setting when they have none of their own ([#942](https://github.com/azimul-kabir/actua/pull/942))
- Upcoming transactions list every scheduled occurrence in the upcoming window, including paid and account-less schedules ([#941](https://github.com/azimul-kabir/actua/pull/941))
- Paid schedules move to their next date, and paid one-off schedules complete, as in Actual ([#940](https://github.com/azimul-kabir/actua/pull/940))
- Posting a transfer schedule moves the money into the other account too ([#939](https://github.com/azimul-kabir/actua/pull/939))
- Renaming or moving a category, or renaming a group, can't create a duplicate name, as in Actual ([#932](https://github.com/azimul-kabir/actua/pull/932))
- Moving a category no longer changes whether it's hidden, and new categories in a hidden group aren't hidden themselves ([#931](https://github.com/azimul-kabir/actua/pull/931))
- Deleting a category that's still in use asks for a category to move its transactions and budget to, as Actual does ([#930](https://github.com/azimul-kabir/actua/pull/930))
- The category picker lists categories by group in budget order and no longer shows categories from hidden groups ([#924](https://github.com/azimul-kabir/actua/pull/924))
- Budget months follow Actual's budget range: older budget rows no longer change To Budget, and the month picker only offers months Actual budgets ([#918](https://github.com/azimul-kabir/actua/pull/918))
- Envelope budget totals include hidden categories, and tracking budgets show saved and projected savings, as in Actual ([#916](https://github.com/azimul-kabir/actua/pull/916))
- Moving money out of To Budget, or covering a negative To Budget, can't move more than is available ([#914](https://github.com/azimul-kabir/actua/pull/914))
- "Copy last month's budget" no longer resets categories that had no budget last month ([#913](https://github.com/azimul-kabir/actua/pull/913))
- Entering a payee in different capitals, like "CAFÉ" for "Café", reuses the existing payee for non-English names too ([#905](https://github.com/azimul-kabir/actua/pull/905))
- Rules for a payee or category that was merged keep matching after the merge ([#900](https://github.com/azimul-kabir/actua/pull/900))
- Merging a payee that earlier payees were merged into keeps their transactions on the new target ([#902](https://github.com/azimul-kabir/actua/pull/902))
- "Color balances" now also colors Balance pills in Plan view ([#892](https://github.com/azimul-kabir/actua/pull/892))

## [1.6.0] - 2026-10-07

### Added

- Switch between downloaded budgets from a row at the top of Manage ([#844](https://github.com/azimul-kabir/actua/pull/844))
- Cover an overspent category's full amount in one tap from the Move Money sheet ([#841](https://github.com/azimul-kabir/actua/pull/841))

### Fixed

- Rules now apply Actual-compatible templates, formulas and split actions, saving generated splits atomically ([#888](https://github.com/azimul-kabir/actua/pull/888))
- Budget table amounts now shrink to fit narrow screens and large font sizes instead of clipping decimals ([#887](https://github.com/azimul-kabir/actua/pull/887))
- Set budgets to zero now also clears income category budgets in tracking budgets, like Actual ([#885](https://github.com/azimul-kabir/actua/pull/885))
- Budget templates round to whole amounts when the budget hides decimals, like Actual ([#884](https://github.com/azimul-kabir/actua/pull/884))
- Average templates now count refunds and round like Actual ([#883](https://github.com/azimul-kabir/actua/pull/883))
- Percentage templates of last month's income now budget like Actual instead of nothing ([#882](https://github.com/azimul-kabir/actua/pull/882))
- Refill templates with a weekly or daily cap now top up to the month's full cap like Actual ([#881](https://github.com/azimul-kabir/actua/pull/881))
- Schedule templates for bills due in later months now save toward them like Actual's sinking fund ([#880](https://github.com/azimul-kabir/actua/pull/880))
- Repeating save-by-date templates whose date has passed now roll forward like Actual instead of budgeting the whole target at once ([#879](https://github.com/azimul-kabir/actua/pull/879))
- Budget templates now set category goals like Actual, so underfunded and overfunded colors match across clients ([#878](https://github.com/azimul-kabir/actua/pull/878))
- Applying budget templates now picks up `#template` notes written in other Actual clients ([#877](https://github.com/azimul-kabir/actua/pull/877))
- Simple budget templates such as `#template 50` and `#template up to 100` now budget like Actual ([#876](https://github.com/azimul-kabir/actua/pull/876))
- Bank sync runs rules before matching, so matched transactions get rule categories and renamed payees no longer leave the bank's name behind ([#875](https://github.com/azimul-kabir/actua/pull/875))
- Rules now run on the other side of a new transfer, like Actual ([#874](https://github.com/azimul-kabir/actua/pull/874))
- Rules now run on transactions imported from files and notifications, like Actual ([#873](https://github.com/azimul-kabir/actua/pull/873))
- The Upcoming Schedules widget now scrolls through every schedule in its period instead of showing only four ([#870](https://github.com/azimul-kabir/actua/pull/870))
- Rules treat transfers like Actual in category-none and transfer conditions ([#872](https://github.com/azimul-kabir/actua/pull/872))
- Rule contains/matches conditions on payee, category and account now compare ids like Actual instead of names ([#871](https://github.com/azimul-kabir/actua/pull/871))
- Rules now see changes made by earlier rules, so chained rules such as rename-then-categorize work like Actual ([#867](https://github.com/azimul-kabir/actua/pull/867))
- Status colors now tint the Balance instead of the Budgeted amount on Budget rows ([#843](https://github.com/azimul-kabir/actua/pull/843))

## [1.5.0] - 2026-10-03

### Added

- Experimental Enable Banking bank sync for European banks, switched on under Settings → Experimental ([#833](https://github.com/azimul-kabir/actua/pull/833))
- Optional status-colored Budgeted amounts on Budget rows, and a customizable "Funded past goal" status for categories above their goal ([#831](https://github.com/azimul-kabir/actua/pull/831))
- Choose the day your Home Income, Spent and Net summary period starts, for pay cycles that don't begin on the 1st ([#830](https://github.com/azimul-kabir/actua/pull/830))
- Transaction search now matches amounts and dates typed in the budget's date format, like Actual ([#829](https://github.com/azimul-kabir/actua/pull/829))
- Merge two selected transactions, such as a bank import and the same purchase entered by hand ([#822](https://github.com/azimul-kabir/actua/pull/822))

### Fixed

- Duplicated transactions are now uncleared, like Actual, instead of keeping the original's cleared state ([#828](https://github.com/azimul-kabir/actua/pull/828))
- Hand-entered transactions no longer record their payee as the imported payee, so imported-payee rules and the Imported payee column match Actual ([#827](https://github.com/azimul-kabir/actua/pull/827))
- Categories with a cover-schedule or save-by-date automation plus a spending automation now show spending progress instead of a full goal bar ([#820](https://github.com/azimul-kabir/actua/pull/820))

## [1.4.1] - 2026-10-01

### Changed

- Budget balances now only use strong color when overspent, Overspent is a clearer red, zero balances are neutral, and Fully spent defaults to the Partially spent color ([#808](https://github.com/azimul-kabir/actua/pull/808))
- The category status color picker offers more colors ([#808](https://github.com/azimul-kabir/actua/pull/808))

### Fixed

- Transactions now save to the account and category you picked when names repeat across accounts or category groups ([#811](https://github.com/azimul-kabir/actua/pull/811))
- Choosing a transfer on a split line no longer creates a payee named "Transfer: …" ([#812](https://github.com/azimul-kabir/actua/pull/812))
- Reconciled transactions now stay cleared, ask before being edited or deleted, and are unreconciled when moved to another account ([#813](https://github.com/azimul-kabir/actua/pull/813))
- Editing only a split's lines no longer fills lines that have no payee with the transaction's payee ([#814](https://github.com/azimul-kabir/actua/pull/814))

## [1.4.0] - 2026-09-30

### Upgrade notes

- Add transaction is now one page: the amount's sign sets expense or income, and pick an account as the payee to make a transfer ([release notes](https://github.com/azimul-kabir/actua/blob/main/docs/releases/1.4.0.md))

### Changed

- Add and Edit transaction is now a single page: the amount's sign sets expense or income, and choosing an account as the payee makes a transfer ([#760](https://github.com/azimul-kabir/actua/pull/760))
- Settings and Manage are now grouped into cards with icons, like Add transaction ([#783](https://github.com/azimul-kabir/actua/pull/783))
- Account details now show the balance up top and group transactions into rounded cards by day ([#786](https://github.com/azimul-kabir/actua/pull/786))
- Budget now shows Ready to Budget as a hero amount and groups categories into rounded cards under each group ([#795](https://github.com/azimul-kabir/actua/pull/795))
- Budget automations now use the same cards, segmented choices and switches as Add transaction ([#789](https://github.com/azimul-kabir/actua/pull/789))
- The schedule editor now matches Add transaction, with the amount up top and fields grouped into cards ([#780](https://github.com/azimul-kabir/actua/pull/780))
- Reports now show each widget in a rounded card under its title, with headline amounts up top ([#791](https://github.com/azimul-kabir/actua/pull/791))
- Editing a budget amount and Category details now match Add transaction, with a hero amount, card rows and a searchable category picker for moving money ([#796](https://github.com/azimul-kabir/actua/pull/796))
- The rule editor and credit card setup now use the same grouped cards as Add transaction ([#781](https://github.com/azimul-kabir/actua/pull/781))
- Import transactions and Connection & Data now group their steps and settings into labeled cards ([#788](https://github.com/azimul-kabir/actua/pull/788))
- Closing an account and adding accounts or categories now use the same grouped cards as Add transaction ([#782](https://github.com/azimul-kabir/actua/pull/782))
- Customize Home, Customize Tab Bar and the reorder screens now show their rows in rounded cards ([#784](https://github.com/azimul-kabir/actua/pull/784))
- Budget automation amounts and notes, split lines in Add transaction, the Table view overview, Manage Categories and Connection & Data now match the card design, and category balance pills use the status color ([#804](https://github.com/azimul-kabir/actua/pull/804))
- Home now shows Ready to Budget as a hero amount and groups its sections into the same cards as Add transaction ([#790](https://github.com/azimul-kabir/actua/pull/790))
- Accounts now shows your total up top and groups accounts into rounded cards with type icons ([#785](https://github.com/azimul-kabir/actua/pull/785))
- Tags, payee locations, backups, schedules and bank sync now show their lists in rounded cards ([#787](https://github.com/azimul-kabir/actua/pull/787))
- Transaction, account, schedule and bank sync sheets now show their actions in rounded cards with icons ([#792](https://github.com/azimul-kabir/actua/pull/792))
- The remaining Budget sheets now show their actions and previews in rounded cards with icons ([#797](https://github.com/azimul-kabir/actua/pull/797))

### Added

- Transactions sent from Tasker and other automation apps now wait in the import review queue ([#802](https://github.com/azimul-kabir/actua/pull/802))
- Tap an upcoming transaction to post it, post it today, skip its next date or complete its schedule ([#740](https://github.com/azimul-kabir/actua/pull/740))
- Edit a schedule's underlying rule from the schedule editor with Edit as rule ([#742](https://github.com/azimul-kabir/actua/pull/742))

### Fixed

- Bank sync now reports timeouts and providers Actua can't sync yet, instead of saying the bank did not return the account ([#800](https://github.com/azimul-kabir/actua/pull/800))
- Bank sync no longer re-imports transactions that a bank sends again under a new ID ([#799](https://github.com/azimul-kabir/actua/pull/799))
- Missed scheduled transactions now stay in the account transaction list, marked as missed, so they can still be posted or skipped ([#798](https://github.com/azimul-kabir/actua/pull/798))
- Restored the category pill on transaction rows, gave new note tags a color, and tidied the calculator, Add tab, note editor and Manage shortcuts after the redesign ([#794](https://github.com/azimul-kabir/actua/pull/794))
- Deleting a transfer, or changing it to an expense or income, now also removes it from the other account ([#754](https://github.com/azimul-kabir/actua/pull/754))
- Editing a transfer no longer changes the other account's cleared state or date ([#755](https://github.com/azimul-kabir/actua/pull/755))
- Transfers to off-budget accounts can now have a category, and editing one keeps it ([#756](https://github.com/azimul-kabir/actua/pull/756))
- Duplicating, categorizing, moving or labeling the receiving side of a transfer no longer reverses it ([#758](https://github.com/azimul-kabir/actua/pull/758))

## [1.3.0] - 2026-09-29

### Upgrade notes

- This release changes a lot of how Actua syncs, stores and backs up budgets. Sync before updating, and keep an independent backup from Actual before using it with a real budget ([release notes](https://github.com/azimul-kabir/actua/blob/main/docs/releases/1.3.0.md))
- If Actua 1.0.0–1.2.0 linked or unlinked a bank account in a budget you also use in Actual, and Actual shows "Update required" on every sync, follow the [recovery steps](https://github.com/azimul-kabir/actua/blob/main/docs/ACCOUNTS_PARITY.md#recovery-for-budgets-linked-by-actua-v100v120) ([#721](https://github.com/azimul-kabir/actua/pull/721))
- After moving Actua to a new phone, sign in again, re-enter custom HTTP headers and budget encryption passwords, and re-trust any self-signed certificate; they are no longer copied ([#706](https://github.com/azimul-kabir/actua/pull/706))
- Opening a budget last saved by an older Actual now upgrades it to Actual's current database format ([#726](https://github.com/azimul-kabir/actua/pull/726))
- Closing an account with no transactions now deletes it, and closing one with a balance requires moving that balance to another account ([#729](https://github.com/azimul-kabir/actua/pull/729))

### Changed

- Custom HTTP header values are now stored encrypted and are no longer copied when moving to a new device ([#706](https://github.com/azimul-kabir/actua/pull/706))
- The Add Credit Card picker now lists credit accounts first ([#687](https://github.com/azimul-kabir/actua/pull/687))
- Tapping a credit card payment reminder now opens that card's account ([#685](https://github.com/azimul-kabir/actua/pull/685))

### Fixed

- Sync errors that need you to act, such as a sync reset in Actual or a wrong device clock, now explain what to do and are no longer retried ([#733](https://github.com/azimul-kabir/actua/pull/733))
- Fixed large catch-up syncs reporting out of sync where Actual would still finish ([#733](https://github.com/azimul-kabir/actua/pull/733))
- Fixed edits made shortly after syncing with a device whose clock runs fast being overridden on other devices ([#732](https://github.com/azimul-kabir/actua/pull/732))
- Running balances on an account's opening day now match Actual ([#731](https://github.com/azimul-kabir/actua/pull/731))
- Fixed renaming or changing the type of an account acting on a different account with the same name ([#730](https://github.com/azimul-kabir/actua/pull/730))
- Closing an account now transfers its balance, deletes empty accounts, offers force close and unlinks bank sync like Actual ([#729](https://github.com/azimul-kabir/actua/pull/729))
- Fixed budgets last saved by an older version of Actual being rejected by Actual after opening them in Actua ([#726](https://github.com/azimul-kabir/actua/pull/726))
- Budgets created in earlier versions of Actua now get Actual's reports dashboard after syncing ([#725](https://github.com/azimul-kabir/actua/pull/725))
- Budgets created in Actua now include Actual's default reports dashboard ([#724](https://github.com/azimul-kabir/actua/pull/724))
- Transactions no longer show deleted payees or categories, and now count as uncategorized like in Actual ([#722](https://github.com/azimul-kabir/actua/pull/722))
- Fixed linking a bank account in Actua causing sync errors in Actual ([#721](https://github.com/azimul-kabir/actua/pull/721))
- Fixed backups failing on Android 10 ([#720](https://github.com/azimul-kabir/actua/pull/720))
- Fixed Actua backups being rejected when imported into Actual ([#720](https://github.com/azimul-kabir/actua/pull/720))
- Fixed switching to a downloaded budget discarding its changes that had not synced yet ([#703](https://github.com/azimul-kabir/actua/pull/703))
- Fixed some downloaded encrypted budgets being unable to sync ([#705](https://github.com/azimul-kabir/actua/pull/705))
- Sign-in and budget access errors now explain what went wrong instead of showing server codes ([#707](https://github.com/azimul-kabir/actua/pull/707))
- Closed credit card accounts no longer show statement history ([#689](https://github.com/azimul-kabir/actua/pull/689))
- TalkBack now reads each card on the Credit Cards screen as a single description ([#688](https://github.com/azimul-kabir/actua/pull/688))
- The credit card due date now follows the selected date format ([#686](https://github.com/azimul-kabir/actua/pull/686))
- Credit card bills, payment reminders and card rows now show the statement amount still owed, and Paid once the statement is paid ([#684](https://github.com/azimul-kabir/actua/pull/684))
- Fixed a possible crash on opening a budget with an invalid synced credit card billing cycle ([#683](https://github.com/azimul-kabir/actua/pull/683))
- Fixed "Hide reconciled transactions" in accounts not following the setting from Actual, and restored its per-account toggle ([#657](https://github.com/azimul-kabir/actua/pull/657))
- When your server session expires, you can now sign in again without losing downloaded budgets or unsynced changes ([#704](https://github.com/azimul-kabir/actua/pull/704))

## [1.2.0] - 2026-09-28

### Added

- Custom reports can show their total and average per period ([#645](https://github.com/azimul-kabir/actua/pull/645))
- About now links to the Actua website, FAQ and Discord server ([#649](https://github.com/azimul-kabir/actua/pull/649))

### Fixed

- Reorder Accounts now shows On budget/Off budget/Closed sections and account groups, both collapsible, with each account's position number, instead of one flat unordered list ([#618](https://github.com/azimul-kabir/actua/pull/618))
- Collapsed category groups on Budget and account sections on Accounts now stay collapsed after leaving and returning to the tab ([#620](https://github.com/azimul-kabir/actua/pull/620))
- Balance Forecast no longer drops scheduled transactions that have no linked account, which was undercounting the scheduled-transaction total and ending/low balance ([#625](https://github.com/azimul-kabir/actua/pull/625))
- Crossover Point's sliding-window date range no longer goes stale after the widget is saved, keeping the "years to retire" projection anchored to today ([#626](https://github.com/azimul-kabir/actua/pull/626))
- Monte Carlo Analysis now plans each year's withdrawal against the prior year's inflation and applies one shared market return across all pots, matching Actual's methodology more closely ([#627](https://github.com/azimul-kabir/actua/pull/627))
- Custom report dashboard cards no longer show a total-sum headline above the chart, matching Actual's PWA ([#629](https://github.com/azimul-kabir/actua/pull/629))
- Crossover Point no longer counts hidden categories in its expenses unless "show hidden categories" is on, matching Actual's PWA ([#635](https://github.com/azimul-kabir/actua/pull/635))
- Balance Forecast now adds scheduled transfers to the receiving account, so transfers between forecast accounts no longer lower the projected balance ([#634](https://github.com/azimul-kabir/actua/pull/634))
- Schedules set to move weekend dates earlier no longer stop after their next occurrence in Balance Forecast, the bills calendar and schedule previews ([#633](https://github.com/azimul-kabir/actua/pull/633))
- Saved reports set to include the current month or week now show it, and week, quarter and last-30-days ranges follow today's date ([#639](https://github.com/azimul-kabir/actua/pull/639))
- Transactions from a deleted category that was merged into another now count toward that category in reports and filters ([#638](https://github.com/azimul-kabir/actua/pull/638))
- Transactions on a merged payee now match that payee in reports, rules and bank sync, and editing them no longer clears the payee ([#641](https://github.com/azimul-kabir/actua/pull/641))
- Saved reports set to Net Payment or Net Deposit now show net amounts like Actual instead of payments only ([#647](https://github.com/azimul-kabir/actua/pull/647))

## [1.1.0] - 2026-09-27

### Added

- Added manual drag-to-reorder for accounts on the Accounts screen ([#603](https://github.com/azimul-kabir/actua/pull/603))
- Accounts synced into Actual's experimental account groups are now displayed grouped on the Accounts screen ([#609](https://github.com/azimul-kabir/actua/pull/609))
- Added an uncategorized-transactions banner to the Budget screen, alongside the overspent-categories one, both now controlled by a single "Show warnings" toggle ([#612](https://github.com/azimul-kabir/actua/pull/612))

### Fixed

- Bank sync now reconciles with an existing manually entered transaction instead of importing it as a duplicate ([#604](https://github.com/azimul-kabir/actua/pull/604))
- Show category balances while picking a category, and preselect the account when adding a transaction from an Account Detail screen ([#608](https://github.com/azimul-kabir/actua/pull/608))
- Off-budget-account transactions with no category are no longer shown or filtered as "Uncategorized" ([#611](https://github.com/azimul-kabir/actua/pull/611))

## [1.0.0] - 2026-09-25

### Changed

- Removed beta status; Actua is now a 1.0.0 release ([#593](https://github.com/azimul-kabir/actua/pull/593))

### Added

- Added "Apply/Overwrite budget templates" actions scoped to a single category group, available by long-pressing the group ([#586](https://github.com/azimul-kabir/actua/pull/586))
- Added a "Set budgets to zero" action to the budget tab's + sheet ([#583](https://github.com/azimul-kabir/actua/pull/583))
- Added a Privacy Policy link to the About page ([#588](https://github.com/azimul-kabir/actua/pull/588))
- Added info and a link to actualbudget.org for new users on the Connection and About screens ([#590](https://github.com/azimul-kabir/actua/pull/590))
- Added a contact email to the About page ([#580](https://github.com/azimul-kabir/actua/pull/580))

### Fixed

- Saving, categorizing, reconciling, and other transaction/category actions no longer briefly freeze the app while the write completes ([#585](https://github.com/azimul-kabir/actua/pull/585))
- Transactions can now be saved with a $0.00 amount instead of the Save button staying disabled ([#578](https://github.com/azimul-kabir/actua/pull/578))
- Auto-Assign now suggests the linked schedule's amount for a "Cover schedule" target instead of always suggesting $0 ([#576](https://github.com/azimul-kabir/actua/pull/576))

## [1.0.0-beta.43] - 2026-09-25

### Added

- Added the remaining currencies from Actual's currency list to the currency setting ([#566](https://github.com/azimul-kabir/actua/pull/566))

### Changed

- Updated the out-of-the-box defaults for the Budget tab, Transactions & Accounts, Display, and the bottom Tab Bar ([#571](https://github.com/azimul-kabir/actua/pull/571))

### Fixed

- The back gesture from Customize Home and Customize Tab Bar now returns to the Settings page they were opened from instead of the Manage root ([#571](https://github.com/azimul-kabir/actua/pull/571))
- The back gesture's final stop before exiting the app now follows the Start page setting instead of always landing on Home ([#569](https://github.com/azimul-kabir/actua/pull/569))
- The Accounts tab's monthly summary now counts a transfer into or out of an off-budget account as an expense or income instead of excluding every transfer ([#562](https://github.com/azimul-kabir/actua/pull/562))
- The Crossover report widget's expense projection now matches transactions by category and date only, like the PWA, instead of also filtering by amount sign, transfers, and off-budget accounts - a refund posted to an expense category now nets against that month's spend instead of inflating the projected expense ([#560](https://github.com/azimul-kabir/actua/pull/560))

## [1.0.0-beta.42] - 2026-09-24

### Fixed

- The Cash Flow report widget no longer counts a post-dated transaction inside the current/in-progress month, matching PWA/Actuali ([#556](https://github.com/azimul-kabir/actua/pull/556))
- The Formula report widget's `query("name")` sub-queries now default to no date restriction (all-time) when no `timeFrame` is saved, and evaluate to 0 for an unknown query name, instead of silently clamping to the current month or matching every current-month transaction ([#555](https://github.com/azimul-kabir/actua/pull/555))
- A saved custom report no longer hard-excludes every transfer; it now follows the "Show uncategorized" toggle and buckets transfers into a synthetic "Transfers" row when grouping by category, matching PWA/Actuali ([#554](https://github.com/azimul-kabir/actua/pull/554))
- A saved custom report with the "Budgeted" balance type now reads budget-engine cells instead of silently summing transaction spend, matching PWA/Actuali ([#553](https://github.com/azimul-kabir/actua/pull/553))
- The Calendar report widget now widens its resolved time frame to whole calendar months before filtering transactions, matching PWA/Actuali, instead of dropping transactions outside a day-level or today-bounded range ([#552](https://github.com/azimul-kabir/actua/pull/552))
- The Spending widget's "all-time" average range now starts from the budget's true earliest transaction instead of the spending-scoped list, matching PWA/Actuali ([#551](https://github.com/azimul-kabir/actua/pull/551))
- The Age of Money report widget no longer lets a post-dated transaction enter its FIFO pool and produce a bogus zero-day age; the pool is now capped at today like the rest of the widget ([#550](https://github.com/azimul-kabir/actua/pull/550))
- The Crossover report widget now defaults its expense-category selection to every non-income, non-hidden category (and honors an explicitly saved empty selection as zero expenses) instead of always matching every category when none is selected ([#542](https://github.com/azimul-kabir/actua/pull/542))
- The Balance Forecast report widget no longer double-counts a scheduled transaction that already posted, which was inflating the scheduled-transaction count and understating the ending/low balance ([#541](https://github.com/azimul-kabir/actua/pull/541))

## [1.0.0-beta.41] - 2026-09-24

### Fixed

- The Age of Money report widget now counts a transfer to an account outside the widget's account filter as an expense, matching the PWA, instead of dropping it whenever the counterpart account is on-budget ([#536](https://github.com/azimul-kabir/actua/pull/536))
- The Crossover report widget now uses the PWA's historical-balance CAGR for its default return, Hampel/median/mean expense projection, and last-historical-balance seeding instead of a safe-withdrawal-rate fallback and plain expense average ([#535](https://github.com/azimul-kabir/actua/pull/535))
- The Budget Analysis report widget now respects its category/category-group filters and shows the budget engine's carried-over balance instead of an unfiltered, non-rolling total ([#534](https://github.com/azimul-kabir/actua/pull/534))
- The Spending report widget no longer excludes all transfers; it now matches Actual's PWA/Web filtering, which only drops the leg on an off-budget account ([#533](https://github.com/azimul-kabir/actua/pull/533))
- The Sankey report widget now breaks income down by source and shows its date range, matching Actual's PWA/Web output ([#528](https://github.com/azimul-kabir/actua/pull/528))
- The Monte Carlo report widget now runs a real success-rate retirement simulation instead of showing a deterministic dollar projection ([#527](https://github.com/azimul-kabir/actua/pull/527))
- The in-line `#tag` pill in a transaction's notes field is now rounded, matching the saved tag chip style instead of a flat rectangle ([#513](https://github.com/azimul-kabir/actua/pull/513))

## [1.0.0-beta.40] - 2026-09-23

### Added

- Cash Flow, Calendar and Spending report widgets now support drill-down to their contributing transactions ([#502](https://github.com/azimul-kabir/actua/pull/502))
- The Sankey report widget now renders as a real flow diagram instead of plain text columns ([#503](https://github.com/azimul-kabir/actua/pull/503))
- Saved `StackedBarGraph` custom reports now render as a real per-category stacked bar chart ([#504](https://github.com/azimul-kabir/actua/pull/504))

### Changed

- The bottom tab bar's quick-add tab is now labeled "Add" instead of "+ Add" ([#501](https://github.com/azimul-kabir/actua/pull/501))

### Fixed

- Recognized `#tags` in a transaction's notes field now get the same pill background as saved tag chips ([#506](https://github.com/azimul-kabir/actua/pull/506))
- Manage Tags' color picker now offers Actual web's full tag color set ([#506](https://github.com/azimul-kabir/actua/pull/506))
- Manage Tags' per-row actions menu now opens anchored to the tapped row instead of the top of the list ([#506](https://github.com/azimul-kabir/actua/pull/506))
- Fixed a crash in the Spending widget's progress bar when one side fully dominated the other ([#500](https://github.com/azimul-kabir/actua/pull/500))

## [1.0.0-beta.39] - 2026-09-22

### Added

- Long-pressing a transaction now enters selection mode with that transaction pre-selected, opening a floating selection bar with Categorize and Label always shown as icon actions and Edit (single selection), Mark cleared/uncleared, Duplicate, Move, Link/Unlink schedule, View schedule and Delete moved into a 3-dot overflow menu; the top app bar's separate Select action is removed
- Recognized `#tags` are now highlighted as you type them in a transaction's notes field, matching the coloring already used for saved tag chips (#493)
- Synced report dashboard charts (Net Worth, Balance Forecast, Age of Money, Crossover, Budget Analysis, Monte Carlo, Cash Flow and Calendar) gained gradient fills, gridlines, axis labels and tappable/draggable tooltips; Cash Flow is now a real grouped income/expense bar chart with a legend, and Calendar gained month navigation, per-day tooltips and magnitude-scaled day bars with correct per-visible-month totals (the app's own Overview page is unaffected)

### Changed

- The transaction balance-impact card now shows the affected budget category's available balance (before, the transaction's impact, and after) instead of the account balance, uses a solid background instead of a low-alpha tint for legibility, and stays up longer before auto-dismissing; it now also appears after editing, deleting or duplicating a transaction (not just creating one), and shows one card per category when a split transaction or a category change on edit touches more than one

### Fixed

- Progress bars for categories with a goal, by-date or cover-schedule target now use customizable colors instead of always drawing in the theme's primary color: Settings → Category status colors gains "Goal in progress" (defaults to the previous primary color) and "Goal reached" (defaults to the Funded green) entries, and a goal only reads as reached once the full target balance is funded, not just this month's installment (#491)
- Fixed the Schedules list's status badge sitting inline with the title next to the amount, where its variable width shifted the amount's position between rows; it now sits on its own row alongside the account name and repeat/date text

## [1.0.0-beta.38] - 2026-09-22

### Added

- Added a customizable bottom tab bar (Settings → Tab Bar): reorder tabs by dragging or with up/down arrows, show or hide each tab (Manage stays pinned and required, and hiding is refused below a 3-tab minimum or above a 5-tab maximum instead of silently no-oping), add a "+ Add" pseudo-tab that opens Add Transaction directly from the bar, and Restore Defaults; Reports can now be shown as its own bottom tab instead of only being reachable from Home and Manage
- When the "+ Add" tab is enabled, the floating Add Transaction button is hidden on tab roots and on a drilled-into account or budget category, since the tab bar already exposes it
- Replaced the "category available" snackbar shown after saving a transaction with an animated balance-impact card that slides up from the bottom showing the account's balance before → after the save, tinted red for expenses and green for income

### Fixed

- Fixed the Reports dashboard-picker dropdown wrapping to its text content's width and using the default menu styling instead of matching the picker card's width, shape and color

## [1.0.0-beta.37] - 2026-09-22

### Added

- Added read-only viewing of saved Actual custom reports, with a donut chart for category/group breakdowns, a viewer-side date, account, category-group and off-budget filter, per-interval (daily/weekly/monthly/yearly) charts with tappable bars, and drill-down from a report segment to its contributing transactions; report calculations share one Actual-compatible aggregator (see `docs/REPORTS_PARITY.md`)
- Added an Income vs expenses report card leading the reports overview: tappable grouped monthly bars (income, expenses, net) that respect the shared date/account filter, with Income and Expenses rows drilling down to contributing transactions; refunds net against their side and same-side transfers and off-budget accounts are excluded
- Report trend charts are now touch-interactive: tap or drag to read the exact value at a point
- Scheduled transactions now appear as upcoming rows in the Transactions tab and inside each account, styled distinctly (italic title, "Upcoming" caption, muted amount, repeat icon) and excluded from balances, running balances and search; a "Show upcoming transactions" toggle in the overflow menu controls them
- Add Transaction now auto-focuses the amount and chains the payee/category/account pickers, and Settings → Budget has a new switch to hide the income group in Budget
- Category status dots now also appear in the Budget Plan view

### Changed

- Saved reports show an explicit empty message when nothing matches, filter chips wrap instead of scrolling horizontally and keep their selection across rotation, a failing filter now shows an inline message and falls back to the report as saved instead of crashing, and report card titles and the off-budget chip are exposed to screen readers
- Saved-report inputs are cached per data version and lookups are shared across saved reports, so reopening reports no longer recomputes unchanged data

## [1.0.0-beta.36] - 2026-09-21

### Added

- Added a dedicated Bank Sync management page (Accounts "+" → Set up bank sync, and Manage → Bank Sync): configure SimpleFIN (setup token) or GoCardless (Secret ID/Key), discover provider accounts, and link them to an existing or newly created account; Accounts now fetches all linked bank accounts via pull-to-refresh, and a single linked account's register can also be refreshed individually. Pluggy.ai is surfaced as not yet supported rather than partially implemented
- Added status dots to category rows and cards, sharing the same color logic as the category progress bar; status colors can be customized per status (or reset to defaults) from Settings → Budget → Category status colors, and the dot itself can be hidden with a new "Category status dot" switch above it

### Changed

- Favorite category cards on Home now open that category's Budget details directly instead of only opening the Budget overview
- Favorite account cards on Home now open that account's transactions directly instead of only opening the Accounts overview
- Repeated back presses/gestures now collapse to the Home tab before exiting the app, instead of stopping on Budget

### Fixed

- Fixed Home's This Month card counting transfers between on-budget accounts as income and spending; it now uses the same category-aware cash-flow calculation as Accounts
- Fixed the certificate trust prompt inspecting and pinning the primary server URL even when a fallback server URL was the one whose connection attempt actually failed with an untrusted certificate
- Fixed Post Transaction Today leaving a just-completed recurring schedule occurrence looking due after it advanced the schedule to its next date; the Bills calendar now still shows that occurrence as paid

## [1.0.0-beta.35] - 2026-09-21

### Added

- Refreshed the Home dashboard with a more compact visual treatment, clearer section hierarchy, and reliable spacing above the floating Add Transaction button; its This Month activity now consistently reflects the selected budget month
- Added pull-to-refresh to Transactions, so a downward swipe refreshes the visible transaction data without leaving the tab
- Added a reverse control to transfer entry, letting you swap the source and destination accounts before saving
- Added the saved category's current available balance to the transaction confirmation cue, making the immediate effect of a categorized transaction easier to see
- Added a `make debug-apk` convenience target for local debug builds

### Fixed

- Fixed recurring schedules manually posted on their due date not advancing to their next occurrence
- Fixed the connection screen remaining in its OpenID loading state after returning from a browser authorization flow that does not complete successfully
- Fixed budget changes appearing unresponsive while the newly selected budget opens; a loader now remains visible until its data is ready
- Fixed tag suggestions with underscores wrapping onto multiple lines instead of remaining readable as one tag

### Safety

- Pull-to-refresh and budget-switch loading only reload local/synchronized views; neither path changes a budget or bypasses the existing CRDT mutation and sync pipeline
- Reversing a transfer changes only the draft before save; saved transfers retain the normal paired-transfer write path

## [1.0.0-beta.34] - 2026-09-20

### Added

- Added a new **Home** tab, replacing Reports in the bottom navigation (now Home | Budget | Transactions | Accounts | Manage): a financial overview with Ready to Budget, Favorite Categories, Favorite Accounts, Upcoming, This Month, Reports and Recent Activity sections, each routing straight into its full screen. Reports remains fully available and reachable from both Home and Manage; a start page previously set to Reports migrates automatically to Home
- Added app-wide favorites for categories, accounts and report dashboards: star a category, account or report from its own screen and it shows up in Home's Favorite Categories/Accounts sections and in a new **Favorites** filter on Budget (composes with Budget's existing filters instead of replacing them) and continues to power the existing Favourite Categories widget. Favorites are a device-local preference, not synced budget data, and hidden/deleted/closed entries are filtered out automatically everywhere they'd otherwise appear
- Added Home customization: reorder Home's sections with a drag handle or the accessible up/down arrows, show or hide any optional section (Favorite Categories, Favorite Accounts, Upcoming, This Month, Reports, Recent Activity), and restore the default layout, from a new "Customize Home" entry on the Home app bar and Settings → Home. Ready to Budget stays pinned first and can't be hidden, since it's Home's primary purpose. The layout is a device-local UI preference (not synced budget data), persisted once per committed change rather than on every drag step, and newly introduced sections are appended deterministically instead of disturbing a saved layout
- Added an Add Transaction shortcut to the Home tab (previously Home had no way to add a transaction at all) and individual shortcuts for favorited reports in Home's Reports section, routing directly to that report instead of only a generic "view all" link

### Changed

- Sped up cold startup by deferring non-critical maintenance work (credit-card reminder refresh, periodic sync registration, widget discovery) off the main thread and until after first composition, instead of running it before/alongside first render
- Polished transition performance across navigation, sheets, reconciliation, settings and Budget: full-screen and sheet transitions now animate transform/alpha only instead of interpolating changing layout bounds, and repeated Budget rows and filter/overview controls use lighter-weight animations instead of expand/shrink layout animation

## [1.0.0-beta.33] - 2026-09-19

### Added

- Added per-server certificate trust on the Connection screen: when a server's certificate can't be verified against Android's trusted authorities, Actua shows the host, issuer, validity dates and SHA-256 fingerprint and lets you explicitly trust that one certificate for that one host (scoped to Actua, with hostname verification still enforced); if the server later presents a different certificate, Actua warns that it changed and asks you to verify the new fingerprint before trusting it

### Fixed

- Fixed the budget group summary row's balance pill not lining up with the category rows below it: the pill compensates for its own centered text padding by offsetting itself past its column's edge, which only stayed on-screen because nothing clipped the overflow — once the totals row's `animateContentSize` (beta.32) started clipping content to its own bounds, that offset got cut off. The first attempted fix dropped the offset, which un-clipped the pill but left its digits sitting inset instead of flush; the second attempt dropped the pill's own text padding instead, which realigned the digits but made the pill's background look lopsided (no breathing room on the trailing side) compared to the nicely padded pill elsewhere on the screen. The actual fix moves the balance pill out of the totals row's `animateContentSize` scope (which now only wraps Budgeted/Spent, the part that actually needs it) so the original offset — and its normal, symmetric padding — works exactly as it does in the category rows below, with nothing left to clip
- Fixed the Connection screen showing the raw `Trust anchor for certification path not found` Java exception message on a failed connection (password or OpenID) instead of telling the user what to do about it; an untrusted server certificate now shows guidance for both causes: a self-signed/private-CA cert needs installing as a user CA certificate scoped to "VPN and apps" (a certificate scoped to Wi-Fi only reproduces this exact error even after installing it), and a publicly-issued cert (e.g. Let's Encrypt via Tailscale) hitting this error usually means the server is sending only its own certificate instead of the full chain, which Android — unlike browsers — won't complete on its own
- Hardened the trusted-certificate hostname check: SANs are verified explicitly during trust inspection, wildcard matching is limited to a single leftmost label, IP-address certificates only match IP hosts, and IPv4 parsing accepts ASCII digits only
- Fixed ordinary budget category progress bars (Plan, table and details) ignoring spending: they now show spent / (absolute spending + positive available balance), including carryover, with shared status colors and accessible spending labels; goal-only, save-by-date, cover-schedule and synced long-goal targets keep their balance-funded progress
- Improved navigation responsiveness: the selected bottom-navigation tab updates immediately, each tab retains its scroll and detail state when you switch away, and Reports now loads off the main thread, appearing at once with a loading state and keeping its last snapshot while a newer one is prepared

## [1.0.0-beta.32] - 2026-09-18

### Added

- Made the Budgets section on the Connection & data screen collapsible (tap-to-toggle chevron), since the budget list can grow long and push Backups and other settings far down the screen

### Fixed

- Fixed saving or deleting a transaction running its local database write on the main thread; it now runs off the main thread so the editor dismisses as soon as the transaction is durably committed locally, without any extra wait for (already-asynchronous) server sync
- Fixed connecting to a self-hosted Actual server over plain HTTP on a local/private network: Android's network security config only allowlisted one developer's hardcoded test IP (`192.168.68.109`) for cleartext traffic, so every other private/local HTTP server was rejected with "Cleartext HTTP traffic not permitted" even though the app's own connection validation already restricts HTTP to localhost/`.local`/RFC1918/link-local/ULA addresses and requires HTTPS everywhere else
- Enabled WAL mode (with a busy timeout) on the local budget database so the background sync worker's connection no longer contends with the UI's connection, reducing SQLITE_BUSY stalls and the app feeling unresponsive while syncing
- Fixed the Accounts view's status filter chips: selecting the "Reconciled" chip (or any status chip) while "hide reconciled transactions" was on left the list empty, because the client-side hide-reconciled filter re-stripped the reconciled transactions the server-side query had already returned; the selected status chip now supersedes the hide-reconciled preference, and the empty-state message reflects whichever chip is active instead of always blaming hide-reconciled
- Fixed HTTPS connections to self-hosted Actual servers using a self-signed or private-CA certificate: the network security config only trusted the system CA store, so a manually installed user CA — the only option for a private certificate on a non-rooted device, including GrapheneOS — was rejected with `Trust anchor for certification path not found`; user-installed CAs are now trusted too
- Fixed `formatDate`/`parseStoredDate` allocating a fresh date formatter and regexes on every call (once per transaction row, per recomposition, while scrolling); hoisted to module-level constants
- Fixed toggling one transaction's checkbox in multi-select recomposing every visible row instead of just the row(s) whose selection state actually changed
- Fixed `ReconcileAccountScreen`'s uncleared-transaction filter re-running unmemoized on every recomposition, including every keystroke of the reconciliation calculator
- Fixed several single-destination reads (Reports' report snapshot, Rules' rule list/support/schedule-ownership lookups, and Reorder Groups' category-group ordering) recomputing on every data change regardless of which screen was visible, instead of only when their own destination is on screen

## [1.0.0-beta.31] - 2026-09-18

### Added

- Added support for custom HTTP headers (e.g. `CF-Access-Client-Id`/`Secret`) sent with every request to the Actual server, configurable from the Connection screen for servers behind an auth proxy like Cloudflare Access
- Added a type picker to the new-account dialog and a "Change account type" action to the account menu; every account previously showed as "Checking" regardless of its actual type
- Release builds now ship an AOT-compiled baseline profile covering startup, tab switching, and core Budget/Accounts/Transactions scroll paths, reducing reliance on JIT warm-up

### Fixed

- Fixed the Transactions search/filter list and its date-grouping, Budget's category-visibility filtering and a category's recent-transactions list, Accounts' section filtering and per-row credit-card lookups, and the Add/Edit Transaction payee/category/account picker all recomputing on every recomposition (e.g. every keystroke or row-selection tap) instead of only when the underlying data actually changes
- Fixed the Budget list re-diffing incompatible row layouts while scrolling between income/Plan/Table sections, reallocating a copy of each group on every header recomposition, and animating the whole Table-view sticky header instead of just the totals row that resizes; money amounts no longer construct a new number formatter on every render
- Fixed loading a budget month's or the accounts list's notes with one synchronous database round-trip per category/account (plus a repeated table-existence check on each one) instead of a single batched query

## [1.0.0-beta.30] - 2026-09-18

### Changed

- Brightened the default theme with a higher-chroma violet/orchid palette (light and dark) and matching success/warning accents
- Replaced the budget month stepper's uneven left/right step arrows with a single YNAB-style control: the month label plus a small down-chevron opening the existing month/year picker, making the whole row one large tap target
- Redesigned the transaction row layout to match Actual Budget's PWA: the cleared/selection indicator moves to the left of the payee and top-aligns with it; the category chip and notes sit directly under the payee flush left; the right side is a single right-aligned column holding the amount, then running balance (or, in the cross-account Transactions tab, the account name in the category chip's color), then the date; added spacing between the amount and cleared tick in the transaction details sheet header
- Moved the running balance onto the category row instead of stacking it under the payee's amount, so enabling it no longer adds extra row height
- Realigned the account summary card's Cleared/Balance/Uncleared values to left/center/right instead of all centered
- Used the theme's primary color for the cleared checkmark instead of a fixed green

### Added

- Added the current billing cycle's date range and a "Statement history" link on a credit card account's Billing cycle card
- Added a per-account "Show credit card section" toggle in the account dropdown menu to hide the billing cycle/statement history section
- Added a global "Notes" toggle under Display settings to hide the notes field on accounts and budget categories

### Fixed

- Fixed progress bars still reading as fully funded for non-monthly "Cover scheduled transaction" and "Save by a date" goals: a locally-known target definition now always wins over Actual's server-synced goal cell, since that cell can be left over from before an automation was last (re-)applied and represent only the current month's installment rather than the true end goal; "Cover scheduled transaction" goals also now resolve their full occurrence amount from the linked schedule directly, instead of only falling back to month-to-month spend progress when no server goal was synced
- Fixed the system back button skipping past credit card statement screens instead of returning to the account page
- Fixed the budget month selector's tap ripple stretching across the full toolbar width instead of hugging the month label
- Fixed budget action sheet transitions (Move to Category/Hold for Next Month, Auto-Assign/Move Money) snapping height instantly while content faded; the whole switch now animates together

## [1.0.0-beta.29] - 2026-09-17

### Changed

- Modernized the entire app onto a shared design system: a new brand color palette (light/dark) derived from Actua's launcher icon, a consistent spacing/shape/typography scale, and shared components (screen headers, list rows, monetary text, bottom-sheet titles) applied across Accounts, Settings, Budget, Transactions, the transaction editor, Reports, Manage/Settings sub-screens, dialogs, sheets, and a final sweep of remaining shape and hardcoded status-color inconsistencies
- Added a "Material You colors" toggle in Settings > Display (Android 12+) to opt into wallpaper-derived dynamic color instead of Actua's own palette, which remains the default
- Removed "New category"/"New category group" from the Budget tab's + menu and the "Manage Categories" section from the Manage tab (both already reachable via Manage Categories); removed "Hide cleared transactions"/"Hide reconciled transactions" from the transactions dropdown menu, redundant with the existing status filter chips

### Added

- Added credit card statement history: a history icon on each credit card row opens the last 3 closed statements with their due amounts, and each statement opens to its own transaction list

### Fixed

- Fixed schedule-owned rules never matching through `RulesEngine`: a posted or edited schedule transaction now always applies its own linked rule's actions and never another schedule's rule
- Fixed the scheduled-transaction catch-up dedup check only bounding by a lower date, which could let an out-of-order or future-dated linked transaction mask and skip an earlier due/missed occurrence
- Fixed transaction row alignment: the running balance line now has proper spacing from the amount, and the amount column top-aligns with the payee text instead of centering against the taller stack

## [1.0.0-beta.28] - 2026-09-17

### Changed

- Restructured the account detail balance header into an always-visible three-column Cleared / Balance / Uncleared row, matching the Actual PWA layout; only Reconciled (and, for credit cards, Available credit / Credit limit, with Credit limit now under Available credit) stays behind the collapsible toggle
- Cover schedule and From history (average) budget automations now support Actual's signed increase/decrease adjustment modifier, and % of income now offers a real picker over available funds, all income, and the budget's actual income categories instead of a fixed "available funds" text note

### Added

- Added a "Running balance" toggle to an account's transaction register overflow menu; when enabled, each transaction row shows the account's balance after that transaction as a smaller line under its amount, computed from the account's full transaction history (including transfers, splits and the opening balance) rather than only the currently visible/filtered rows, and persists across sessions
- Added a "Copy last month's budget" action to the Budget screen's overflow menu, which copies the previous month's budgeted amounts for visible expense categories (plus visible income categories for tracking budgets) into the selected month; hidden categories and groups are left unchanged

### Fixed

- Fixed a percentage budget automation's selected income category being silently discarded and replaced with the default on decode

## [1.0.0-beta.27] - 2026-09-17

### Changed

- Redesigned Budget Automation as a dedicated full-page editor matching upstream Actual Budget's mobile structure: a separate "Automations" list (Fixed amount, Cover schedule, Save by date, % of income, From history, Refill to cap, Whatever is left) and "Options" section (Balance cap, Long-term goal), each capped at one per category; Refill to cap no longer carries its own amount and instead ties to the sibling Balance cap automation, as it does upstream
- Replaced the Reorder Categories screen with a full Manage Categories page (create/rename/hide groups and categories, delete a category, move a category to another group) and a separate Reorder Groups screen for group-only ordering; category drag now only mutates local state during the drag and persists once on drop (reverting on failure), starts immediately from a large handle instead of waiting for a long-press, and auto-scrolls near the list edges
- Tapping Ready to Budget / To Budget now opens the Budget Summary sheet already expanded in its "Move to Category" state instead of the collapsed action-selection state that needed a second tap
- Restyled the Plan-view "Ready to Budget" overview card from a 28dp to a 14dp corner radius to match the other cards in that view

### Fixed

- Fixed budget progress bars ignoring "Have amount by a date" and "% of income"/goal-based (`BY_DATE`/`GOAL`) targets until an unrelated whole-budget "Apply Templates" run synced the goal amount from the server; the goal is now computed locally from the target definition so progress reflects it immediately
- Fixed the target editor excluding "Cover schedule" targets from its type picker and silently dropping the linked schedule when saving an existing schedule-linked target; added a schedule picker to select, change, or clear the link, and fixed the details card to show the linked schedule's name/amount instead of $0.00

## [1.0.0-beta.26] - 2026-09-16

### Changed

- Reworked the To Budget summary into a single flat sheet: tapping the Ready/To Budget amount now shows "Move to Category" and "Hold for Next Month" as direct tiles instead of behind a "⋮" overflow menu; a "Reset Hold" tile appears directly once an amount is held
- Enabled R8 code shrinking and resource shrinking for release builds to reduce APK size

### Fixed

- Fixed the "Syncing budget… Showing local data." banner appearing on every local edit (adding/editing transactions, budgeting a category, toggling cleared, etc.); it now only appears for app-open and background syncs, which can bring in changes the screen doesn't have yet, not for the upload triggered by an edit you just made

## [1.0.0-beta.25] - 2026-09-16

### Added

- Added a "Duplicate" transaction action to the transaction bottom sheet, transaction details sheet, and the multi-select bulk-actions menu; duplicating creates an immediate, unlinked copy of the transaction(s) rather than opening the editor
- Long-pressing a transaction now offers a "Select" action that enters multi-select mode with that transaction pre-selected, in addition to the existing app-bar select toggle
- Added Budget category view filters (Overspent, Underfunded, Overfunded, Money Available) as a FilterChip row in the Budget toolbar, alongside the existing hide-fully-spent and show-hidden filters; the selection persists across sessions
- Added query-level transaction status filters (Uncategorized, Uncleared, Cleared, Reconciled) as a FilterChip row on the Transactions screen, filtering directly at the database layer
- Added drag-to-reorder for budget category groups and categories via a new Reorder Categories screen (Manage → Categories), with drag handles and up/down buttons as a non-drag accessible alternative; categories can be moved between expense groups, while the income group's position stays fixed
- Added a "Hold for next month" / "Reset next month's buffer" action to the To Budget row menu (Plan and classic budget views) for envelope budgets, letting part or all of a month's To Budget amount carry to next month instead of being budgeted immediately

### Changed

- A category explicitly chosen in the transaction form (or typed before a payee-triggered rule preview) now survives a matching rule instead of being overwritten; an empty or inferred category is still filled in by rules as before

### Fixed

- Fixed "View schedule" (from the Transactions multi-select bulk menu) not returning to the Transactions screen after back/save/delete on the opened schedule; it previously always dropped you onto the Schedules list or Bills calendar
- Fixed the budget progress bar for "Have amount by a date" and "Cover scheduled transaction" targets tracking only this month's installment instead of the overall goal; a category funded 10% toward a multi-month target now shows 10% progress instead of 100% once that month's slice is met

## [1.0.0-beta.24] - 2026-09-15

### Added

- Added multi-select mode to Transactions: a select toggle enables checkbox-based multi-selection with a bulk-actions menu for mark cleared/uncleared, delete, link to schedule, unlink schedule, and (for a single linked selection) view schedule

### Fixed

- Fixed a spurious error banner (e.g. a raw `CertPathValidatorException`) appearing on cold app launch, most noticeably via the Add Expense/Income/Transfer/Search home-screen shortcuts; the automatic app-open sync is opportunistic and no longer surfaces transient network failures as a Snackbar, since they're already recorded for the Connection screen and resolved by the next sync attempt
- Fixed the transaction notes `#` tag autocomplete dropdown dismissing and reopening the on-screen keyboard on every keystroke while a tag token is active; the suggestion popup no longer takes window focus, so the keyboard stays open while suggestions update live underneath

### Safety

- Bulk delete requires an explicit confirmation naming the number of transactions before any deletion occurs, and merging selected transactions is intentionally not offered in this release since its semantics (which fields win, how splits reconcile) still need a separate design discussion

## [1.0.0-beta.23] - 2026-09-15

### Added

- Added a read-only Upcoming Schedules home-screen widget: overdue-first ordering, relative due labels (Today/Tomorrow/In N days/N days overdue), a per-instance configurable 7/14/30-day period, a compact layout for smaller sizes, and a tap-through deep link to Scheduled Transactions
- Added a tappable `#` trailing icon to the transaction Notes field, matching Actual's mobile UI, for starting a tag without typing `#`

### Fixed

- Fixed transaction notes `#` tag autocomplete never appearing in Add/Edit Transaction; typing `#` in the main Notes field or a split note now shows matching-tag suggestions and an inline "Create #tag" option, as already documented

### Safety

- The Upcoming Schedules widget is read-only; no financial mutation (post, skip, complete) is reachable from it, and it respects hide-balances, currency, and decimal-place display preferences

## [1.0.0-beta.22] - 2026-09-15

### Added

- Added full Actual Budget tag support: colored tag rendering consistent across every transaction list, `#` autocomplete with inline tag creation in transaction notes, a native Manage Tags screen for create/edit/delete/color/hidden state, and tap-a-tag transaction discovery/filtering, all backed by Actual's canonical tag dataset and refreshed after sync
- Added a README hero image and a mobile-friendly screenshot gallery

### Changed

- Budget category progress bars now fill toward an active budget-automation goal instead of always reading as spend-down, so a long-term funding goal shows real progress before anything is spent

### Fixed

- Fixed colored transaction-note tags rendering inconsistently across transaction lists, including tag metadata schema handling and cache invalidation after sync
- Fixed transfer transactions not applying matching Actual rules; selecting a destination account now triggers rule evaluation and applies supported actions such as Notes and Cleared

### Safety

- Tag rendering remains display-only and never mutates transaction notes or synchronized tag metadata, with unknown or malformed tag metadata falling back to normal text
- Categories without an active goal keep their existing spend-down progress behavior unchanged, and transfer rule matching preserves Actual's canonical transfer-payee representation and linked transfer persistence

## [1.0.0-beta.21] - 2026-09-14

### Added

- Added full standalone Balance Cap editing with daily, weekly, and monthly cadence, weekly start dates, and retain-overflow controls while preserving Actual's stored automation semantics
- Added Actual Budget tag-colour rendering for recognized transaction-note tags using synced tag metadata, with readable foreground colours and safe fallback styling

### Changed

- Simplified the project README around installation links, core features, screenshots, demo access, credits, community, and licensing
- Balance Cap automations now participate as a distinct supported category automation instead of being exposed through refill-style editing

### Fixed

- Corrected ongoing sync-status layout on Connection & Data so the progress indicator remains visible, aligned, and properly spaced on narrow screens

### Safety

- Advanced or malformed Balance Cap definitions remain protected from silent rewriting, and tag rendering is display-only and does not modify transaction notes or tag metadata

## [1.0.0-beta.20] - 2026-09-14

### Added

- Added schedule-driven budget funding for resolved active schedules, including recurring occurrence counts, amount-range midpoints, priority ordering, and available-funds clamping
- Added current-month percentage budget contributions from available funds, all income, or a specific income category, plus exact previous-month copy targets
- Added notes-managed month-end cleanup groups with deterministic cent-preserving sink distribution, overspend filling, preview, and atomic application

### Changed

- Expanded budget automation compatibility to support schedule, percentage, remainder-limit, and notes-managed templates while preserving Actual's priority and source-validation rules
- Updated the app for Android 17/API 37 readiness and aligned the audited Actual-compatible backend schema with Actual Budget v26.9.0

### Fixed

- Hardened encrypted budget download and open recovery so invalid or incomplete local state is detected before it can be restored or used

### Safety

- Unresolved, malformed, completed, unsupported, mismatched, and prior-month percentage automations remain read-only rather than being approximated or rewritten
- Cleanup and whole-budget automation changes remain preview-first, stale-checked, integer-cent calculations written as atomic CRDT batches

## [1.0.0-beta.19] - 2026-09-13

### Fixed

- Account monthly Income, Expenses, and Net now use Actual category classification, exclude transfers and uncategorized cash flow, and count categorized split portions without double-counting their parent
- Ongoing synchronization status now stays below the Android system status bar, and nearby payee results have clear compact spacing below the refresh action
- Matching Actual rules now populate supported account, category, cleared, notes, date, amount, and payee fields immediately in the new-transaction form

## [1.0.0-beta.18] - 2026-09-13

### Added

- Added automatic nearby-payee suggestions and inline actions to save or remove synchronized payee locations
- Added review-first XLSX and text-based PDF statement imports alongside CSV
- Added reusable CSV import profiles with configurable columns, delimiters, date formats, and amount-sign handling
- Added review-first pasted or shared SMS and email transaction alerts
- Added optional, per-app on-device capture of incoming financial notifications for later review

### Changed

- App-open synchronization now refreshes immediately when returning from the background, while scheduled WorkManager refreshes run independently and expose distinct status timestamps
- Import review now explains duplicate warnings, preserves import history, and shows confidence and account hints for notification candidates

### Safety

- Notification access remains disabled until explicitly enabled, limits capture to selected apps, parses alerts on-device, and never creates transactions without review and confirmation
- Payee location requests remain foreground-only, and automatic location recording remains separately opt-in
- Statement and notification imports exclude malformed candidates and require an explicit review step before writing to the budget

## [1.0.0-beta.17] - 2026-09-13

### Changed

- Nearby payee lookup now accepts a recent valid location and requests all suitable enabled Android providers concurrently, so a slow indoor GPS fix no longer blocks faster fused or network results
- The **Manage** bottom tab now uses a dedicated Tune icon instead of the overflow-style three-dot icon
- Forward and Back animations inside **Manage → Settings** now consistently follow the page hierarchy

### Safety

- Nearby location requests remain one-shot and foreground-only, retain the 500-metre accuracy and matching limits, and cancel every outstanding provider request after success or timeout

## [1.0.0-beta.16] - 2026-09-12

### Added

- Added review-first CSV bank-statement import with editable candidates, malformed-row exclusion, duplicate warnings, and batched transaction creation
- Added opt-in foreground-only location-aware payee suggestions, eligible transaction recording, 500-metre deduplication, and synchronized location management
- Added a dedicated **Bills & Calendar** destination for scheduled transactions and configured credit-card due dates
- Added weighted remainder category automations that distribute Ready to Budget after higher-priority targets

### Changed

- Replaced the **More** bottom tab with a task-focused **Manage** hub for Automation, transaction/data tools, and financial setup
- Moved general preferences behind the Settings gear in Manage and automatically migrate an existing **More** start-page preference to **Manage**

### Fixed

- Blank transaction amount fields no longer shift when focused or while their caret blinks

### Safety

- Location recording is disabled by default, requests foreground permission only after explicit use, never tracks in the background, and stores coordinates in the synchronized Actual budget
- CSV imports require review and approval before writing transactions and warn about likely same-account duplicates

## [1.0.0-beta.15] - 2026-09-12

### Fixed

- Successful OpenID Connect sign-in now returns directly from the browser to Actua instead of leaving the user on a stale or expired OIDC interaction page

### Safety

- The Actual session token remains confined to the temporary localhost callback and is never included in the Actua deep link
- Browsers that do not follow the automatic app redirect still receive a safe fallback page with a manual **Return to Actua** link

## [1.0.0-beta.14] - 2026-09-12

### Added

- Added OpenID Connect (OIDC) sign-in for Actual servers that use OpenID authentication
- Added browser-based provider authorization with a temporary localhost callback that captures the resulting Actual session token

### Changed

- Password login now explicitly requests Actual's password login method so password and OpenID configurations remain compatible where the server permits both
- Compact icon-only bottom navigation now uses one consistent background through the Android system bottom inset

### Fixed

- Blank transaction and split amount fields no longer shift layout when focused or when the custom cursor starts blinking

### Safety

- Identity-provider client IDs and secrets remain configured on the Actual server; Actua only receives the resulting Actual session token
- OpenID callback listening is limited to localhost rather than being exposed to the LAN

## [1.0.0-beta.13] - 2026-09-12

### Added

- Added multi-automation category editing with explicit priority ordering for
  supported UI-managed target definitions
- Added goal-only balance targets that track a desired balance without
  automatically assigning money
- Added configurable date and number formatting under **More → Display**

### Changed

- Category automation evaluation now preserves priority order when several
  supported definitions apply to the same category
- Bottom navigation labels now remain on one line and automatically resize when
  horizontal space or display scaling is constrained
- Hiding bottom-navigation labels now switches to a compact 64 dp icon-only
  content area while preserving the system bottom inset and accessible controls

### Safety

- Unknown and notes-managed automation definitions remain read-only and are not
  overwritten by the category automation editor
- Goal-only targets do not assign money during Auto-Assign or whole-budget
  template application

## [1.0.0-beta.12] - 2026-09-11

### Added

- Added an Android document picker for importing exported Actua backup archives into the managed Backups list
- Added preview-first whole-budget application for supported category targets, including per-category changes, net budget impact, unchanged-target counts, and explicit unsupported-automation disclosure
- Added safe category and category-group deletion, ordinary-payee deletion and merge, and category/group reordering through Actual-compatible CRDT mutations

### Changed

- Imported backups now pass the existing archive, metadata, database, size, and unsafe-entry validation before they become available to restore
- Whole-budget target application writes confirmed changes as one synchronized CRDT batch, rejects stale previews, and performs no writes when reapplied without changes
- Expanded backend parity documentation with pinned Actual and Actuali automation references and clear boundaries for advanced automation and cleanup work
- Added representative Android 9 and Android 17 compatibility checks and broader financial data-integrity regression coverage

### Safety

- Importing a backup never replaces the active budget; restore remains a separate confirmed action with the existing one-tap pre-restore revert
- Backups belonging to another budget are rejected rather than silently installed
- Unsupported schedule, percentage, remainder, long-term-goal, notes-managed, and cleanup automations remain untouched rather than being approximated

## [1.0.0-beta.11] - 2026-09-11

### Added

- Added a manual **Build Test APK** GitHub Actions workflow for device testing without publishing a GitHub release
- Test APKs install as a separate **Actua Test** app using `com.azimulkabir.actua.test`, with separate Android app data from normal Actua

### Changed

- Redesigned Budget Snapshot and Quick Transaction widgets with responsive **2x2** layouts and compact **3x1/4x1** resize variants
- Reduced Account Balances and Favourite Categories to practical **2x2** layouts with tighter Material You spacing
- Improved Favourite Categories progress bars and shared widget spacing while preserving dynamic color, dark mode, privacy formatting, and deep links
- Added immediate widget layout refresh when Budget Snapshot or Quick Transaction is resized on the launcher

### Fixed

- Replaced the Add expense launcher shortcut artwork with an unambiguous minus icon so it no longer appears like Add income on Pixel Launcher

## [1.0.0-beta.10] - 2026-09-11

### Added

- Added Material You home-screen widgets for the monthly budget snapshot,
  configurable favourite categories, quick transaction entry, and configurable
  account balances
- Added app-icon long-press shortcuts for Expense, Income, Transfer, and Search
- Added direct widget navigation to the matching budget, category, account,
  transaction-entry, and search screens

### Changed

- Widgets refresh after local changes, successful synchronization, relevant
  display-preference changes, app foregrounding, and Android periodic updates
- Widget amounts respect Actua's balance privacy, currency, decimal, light/dark,
  and supported Material You dynamic-color settings
- Documented the required issue-first, linked-pull-request development workflow

## [1.0.0-beta.9] - 2026-09-11

### Changed

- Removed opaque dependency metadata from APK and app bundle signing blocks for
  F-Droid-compatible source and binary verification
- Added version 26 store metadata and F-Droid submission documentation

## [1.0.0-beta.8] - 2026-09-10

### Changed

- Made manual Disconnect & Reset perform a final synchronization before clearing
  server-bound local data, with an explicit force-disconnect choice if sync fails
- Preserved device preferences and the local demo budget during disconnect cleanup

### Fixed

- Made transaction and split amount fields consistently follow the selected
  display currency, including Use Remaining and split remainder text
- Added currency-formatting regression coverage for supported display modes

## [1.0.0-beta.7] - 2026-09-10

### Fixed

- Fixed a startup crash when creating or opening the built-in demo budget

## [1.0.0-beta.6] - 2026-09-10

### Added

- Added a built-in local-only demo budget that can be opened without an Actual server and reset from Connection & Data
- Added realistic demo data covering checking, savings, a credit card, an off-budget investment account, six months of transactions, paired card-payment transfers, cleared/uncleared/reconciled states, category targets, rules, scheduled transactions, notes, and report dashboard data
- Added explicit sync protection for the reserved `demo` budget so it cannot be uploaded even when server credentials are configured

## [1.0.0-beta.5] - 2026-09-10

### Added

- Added schedule creation from Android with account, payee, amount, date,
  recurrence, and automatic-posting controls
- Added a dedicated repeat editor covering daily, weekly, monthly and yearly
  patterns, weekend handling, bounded endings, and occurrence previews
- Added linked transaction history to schedule details with safe unlinking
- Added recurring-transaction discovery with ranked suggestions and selectable
  schedule creation
- Added a monthly Bills calendar with recurring and card-bill views, due-date
  projection, status totals, date filters, and schedule actions

### Changed

- Refined Bills and schedule navigation so adding, editing, posting, skipping,
  and deleting return to the correct screen and refresh immediately
- Documented YNAB as a mobile UI design reference while clarifying that Actua
  independently implements its interface and contains no YNAB code or assets

### Fixed

- Moved Bills calendar database loading off the UI thread
- Added confirmation before deleting a schedule from the Bills calendar and
  limited Skip Next Date to applicable recurring schedules

## [1.0.0-beta.4] - 2026-09-09

### Changed

- Added consistent forward and back transitions to Reconcile and every nested
  Preferences page under More

### Fixed

- Removed the global Transaction button from the Reconcile workflow so it no
  longer covers the reconciliation keypad

## [1.0.0-beta.3] - 2026-09-09

### Added

- Added a complete scheduled transaction editor with recurrence, weekend handling,
  end conditions, upcoming dates, automatic posting, and lifecycle actions
- Added synced category targets for monthly spending, monthly saving, save-by-date,
  refill-to-cap, weekly spending, and recent-spending averages
- Added target-aware Auto-Assign and target summaries to category details
- Added mobile account reconciliation with exact bank-balance comparison, inline
  uncleared-transaction review, optional adjustments, and cleared-transaction locking

### Changed

- Made payee search update with every typed character and show ordinary payees and
  matching transfer accounts together in one alphabetical result list
- Kept transfer accounts in their own alphabetical section when the search is blank

### Fixed

- Kept split parents and children aligned when their cleared status changes and
  preserved reconciled transactions as locked records

## [1.0.0-beta.2] - 2026-09-09

### Changed

- Placed the full-width transaction Save button directly after the Cleared toggle
  so it scrolls naturally as part of the add and edit transaction form
- Replaced scheduled-row overflow actions with a single navigation chevron and
  aligned the amount and recurrence date to the same trailing edge
- Changed calculator keys from outlined buttons to filled Material surfaces

### Added

- Added a dedicated scheduled transaction editor with synchronized Save and Delete actions
- Added a tappable Actua GitHub repository link to the About page

## [1.0.0-beta.1] - 2026-09-09

First beta of the 1.0 release line.

### Added

- Ported every dashboard widget currently rendered by Actuali: Age of Money,
  Formula, Custom Report, Calendar, Crossover, Budget Analysis, Sankey, Balance
  Forecast, and Monte Carlo
- Added native Material cards, charts, calendar grids, category bars, comparison
  series, and forecast displays for the newly supported report widgets

### Changed

- Updated fresh-install defaults to use Plan view with overview and progress bars,
  enable transaction and account options, start on Budget, use no currency
  override, and hide decimal places
- Replaced the floating transaction Save action with a full-width bottom button
  and matched transaction keypad borders to the Budget keypad
- Grouped Accounts, Transactions, and Reports toolbar actions inside Material
  pill-shaped surfaces and added Accounts controls for monthly summary, expanding
  all groups, and collapsing all groups
- Promoted Rules and Scheduled Transactions to separate visible sections on More
- Expanded More with an About Actua page containing version, project purpose,
  developer information, compatibility, upstream credits, independence notice,
  and license information

### Fixed

- Aligned Scheduled Transaction names, status chips, amounts, recurrence details,
  accounts, and overflow actions into consistent responsive rows
- Corrected nested Settings navigation so Android Back returns directly to More
  instead of requiring an extra gesture

## [0.1.0-beta.3] - 2026-09-09

### Added

- Added an Actuali-style backup manager with automatic app-background backups,
  retention, restore, one-tap pre-restore revert, per-backup export, and optional
  mirroring to a user-selected device folder
- Added live sync status, last successful sync, last scheduled background refresh,
  and a manual Sync Now action to Connection & Data
- Added Actual-compatible blank-budget creation plus confirmed server-budget deletion
- Added synced Actual dashboard pages and widget ordering with native Summary,
  Net Worth, Cash Flow, Spending, and Markdown cards

### Changed

- Replaced the previous fixed Reports overview with the dashboard configured in
  Actual Budget, including synced names, ordering, timeframes, filters, spending
  comparisons, and budget-based comparison values
- Kept unsupported synced dashboard widget types visible with a clear availability
  notice instead of silently dropping them

### Fixed

- Kept report aggregation split-aware and excluded transfers, off-budget accounts,
  and income categories where required by Actual's report calculations
- Corrected backup restore and archive display handling for all backup item types

## [0.1.0-beta.2] - 2026-09-08

### Added

- Added a searchable Scheduled Transactions screen with due-state visibility and skip, complete, restart and delete actions
- Added opt-in Android credit-card payment reminders for 7, 5, 3 and 1 days before the calculated due date
- Added a persistent app-wide option to hide reconciled transactions from lists and searches

### Changed

- Sorted credit cards with unpaid balances first, followed by their upcoming payment due date
- Restored the transaction Save action to its fixed bottom-right position instead of moving or duplicating it around the keyboard
- Matched transaction amount entry to the existing compact Budget-tab keypad without an extra amount or Save row above the keys

### Fixed

- Made backspace visually remove every part of calculator expressions such as `100 + 100`, including the pending operator
- Revalidated notification permission at delivery time so revoked access cannot crash a due-date reminder

## [0.1.0-beta.1] - 2026-09-08

First public beta release.

### Added

- Added fixed day-of-month credit-card payment dates while retaining the existing days-after-statement option
- Added fixed-date handling for short months and a compatible fallback offset for older Actua and Actuali builds

### Changed

- Global transaction search now queries complete local history and matches split-child payees, notes, imported descriptions and categories
- Updated rule documentation to reflect the existing editor, supported standard actions and CRDT mutation support

### Fixed

- Recovered missing, malformed and epoch-like sync clocks from the local message-log high-water mark without discarding pending changes
- Removed categories from off-budget standard and split transactions during creation, editing, account changes and rule processing

## [0.1.0-alpha.14] - 2026-09-08

Fourteenth public testing release.

### Changed

- Signed GitHub release APKs with one persistent release key so alpha.14 and later builds can upgrade each other in place
- Added release-signature verification before publishing an APK

### Important

- Earlier releases used temporary GitHub runner debug keys. Back up and synchronize Actua, uninstall the older build once, then install alpha.14. Future persistently signed releases will install as normal updates.

## [0.1.0-alpha.13] - 2026-09-08

Thirteenth public testing release.

### Added

- Added predictable Android-style bottom navigation with per-tab state restoration and reselect-to-top behavior
- Added category-aware Back navigation from View all and Transactions this month to the originating Category Details page

### Changed

- Attached the transaction Save action directly above the amount and split keypads without relying on a fixed floating offset
- Matched the Save action color to the main Transaction action and hid bottom navigation during Add/Edit Transaction

### Fixed

- Kept Plan expense-category and account separators above opaque row backgrounds so they remain visible
- Removed excessive spacing between the transaction Save action and the amount keypad

## [0.1.0-alpha.12] - 2026-09-08

Twelfth public testing release.

### Changed

- Added clearly visible inset separators between Plan categories and between accounts while preserving clean group boundaries
- Kept the transaction Save button visible above both the built-in amount keypad and the Android system keyboard

### Fixed

- Removed the blocked focus overlay shown after tapping the Amount field in Add or Edit Transaction

## [0.1.0-alpha.11] - 2026-09-08

Eleventh public testing release.

### Added

- Added a category-specific Transaction button that preselects the category and returns to its details page after saving, cancelling or pressing Back
- Added direct Budget, Move Money and Auto-Assign actions to the redesigned category summary

### Changed

- Redesigned Category Details around a balance-focused summary card, compact category settings and a unified recent-activity card
- Moved category rename, visibility, deletion and current-month transactions into the top overflow menu
- Reused the expandable budget keypad for Category Details Budget, Move Money and Auto-Assign actions
- Made Plan category separators clearer while retaining the same first-, middle- and last-row behavior as Table view

### Fixed

- Opening a zero transaction or split amount now clears the displayed 0.00 before the first digit is entered

## [0.1.0-alpha.10] - 2026-09-08

Tenth public testing release.

### Added

- Added an account-specific Transaction button that preselects the open account and returns to that account after saving or cancelling
- Added persistent Icons only and Icons and names choices for the bottom navigation bar
- Added a global Current balance summary setting, synchronized with the account-page display menu
- Added account-page controls for showing the current balance summary and notes

### Changed

- Moved From, To and Available to move into the existing budget keypad instead of opening a separate Move Money page
- Made Auto-Assign suggestions expand inside the existing budget keypad
- Kept complete transaction calculator expressions visible while entering amounts, then replaced them with the final result on confirmation
- Renamed Working balance to Current balance throughout the interface
- Made Plan view progress bars, spending details and group totals independently configurable while leaving Table view unchanged

### Fixed

- Allowed large Plan group balances to use enough width instead of being clipped to a minus sign

## [0.1.0-alpha.9] - 2026-09-07

Ninth public testing release.

### Changed

- Rebuilt Move Money as a fixed full-page flow with From and To category selectors, balances, and a swap action
- Added an inline Move Money amount cursor and prevented confirmation when the amount exceeds the source balance
- Unified amount-entry keyboards around a compact equal-size grid with addition, subtraction, clear, decimal/sign, and backspace controls
- Removed multiplication, division, and separate equals controls from budgeting keypads
- Kept the compact Material key styling while standardizing the four-row keypad layout

## [0.1.0-alpha.8] - 2026-09-07

Bugfix testing release.

### Fixed

- Replaced the transaction editor's bottom action row with a fixed extended Save button
- Moved Cancel to the top-left close control and Edit-mode Delete to the top-right
- Kept transaction fields scrollable above the floating Save button

## [0.1.0-alpha.7] - 2026-09-07

Seventh public testing release.

### Changed

- Anchored the Plan Ready to Budget amount left and its label right
- Matched group-total amount typography to category balance amounts
- Kept the full category details page inside the app's safe content bounds
- Made recent category transactions open the shared view mode with Edit and Delete actions
- Slimmed every calculator key vertically and forced calculator sheets to open fully expanded
- Removed calculator drag handles, added compact close controls, and replaced budget action glyphs with Material icons
- Replaced the center Add tab with a dedicated Transactions tab and date-grouping controls
- Added an adaptive Material `+ Transaction` button to Budget, Accounts, Transactions, and Reports
- Replaced full-width transaction editor actions with compact Save, Delete, and Cancel buttons
- Hid the fixed Category field from transfer entry while preserving transfer behavior

## [0.1.0-alpha.6] - 2026-09-07

Sixth public testing release.

### Changed

- Replaced transaction cleared-state letters with compact green or gray check controls without changing amount alignment
- Transaction taps now open a read-only detail sheet with explicit Edit and Delete actions
- Global search transaction results now use the same detailed row and view flow as All Accounts
- Restored the compact single-line Ready to Budget overview in Plan view
- Aligned Table overview amounts and category balance pills to the same column anchors used by Plan view
- Unified transaction, Budget, To Budget, and Move Money calculators around one compact equal-size Material key grid
- Replaced Budget entry headings and separate amount labels with a focused inline amount and cursor
- Moved category details to a dedicated full-screen view with centered summaries and denser auto-assign choices
- Limited the To Budget pressed state to its rounded amount pill instead of the full overview cell

## [0.1.0-alpha.5] - 2026-09-07

Fifth public testing release.

### Added

- Global Material You search across transactions, accounts, payees, categories, notes, and transfer accounts
- Unified category budget sheet with Budget entry, Auto-Assign, Move Money, Details, recent transactions, notes, rollover, rename, hide, and deletion actions
- Screenshot-inspired Material You calculators for transaction amounts and category budgeting

### Changed

- Redesigned transaction rows with category chips, notes, cleared status, per-row dates when date grouping is disabled, and account context in All Accounts
- Transfers in All Accounts now identify both source and destination accounts, while individual account views omit the current account
- Saving a new transaction now opens All Accounts transactions
- Renamed Assigned to Budgeted and Available to Balance throughout the Budget views
- Made the complete category row open Budget entry in both Table and Plan views; amount fields no longer have separate tap actions
- Unified the Plan and Table overview layouts and added aligned pills to To Budget and Balance amounts
- Plan group Budgeted totals are shown only while the group is collapsed

## [0.1.0-alpha.4] - 2026-09-07

Fourth public testing release.

### Added

- Full-screen Material account, payee, and category selectors with immediate search, alphabetical sections, selected-item indicators, transfer-account grouping, new-payee creation, and account balances
- A persistent availability-focused Plan budget view alongside the existing table view
- Interactive Plan figures: Assigned opens assignment and money-moving actions, while Spent opens the category's transactions for the selected month
- Ready to Assign and To Budget funding flows for assigning money to categories or covering a negative To Budget balance
- Source of Fund/Income as the final Budget section, with Actual-backed received totals and income-safe actions

### Changed

- Adopted the original Actua Fold A as a fully scalable SVG and native Android vector icon
- Preserved the solid violet adaptive background with matching Android 13+ Material You vector geometry
- Aligned account working-balance values by moving the disclosure control beside the label
- Remembered collapsed account summaries and Budget category groups across navigation and app restarts
- Replaced always-open account and category note forms with compact tappable note rows and focused editors
- Added a tappable Budget month label with a Material month-and-year selector
- Ported Actuali's rule manager with searchable summaries, stage ordering, all/any conditions, typed values, entity pickers, and editable actions
- Added Actual-compatible CRDT rule creation, updates, deletion, schedule-owned rule protection, and native transaction execution
- Added editable primary and fallback Actual server URLs without disconnecting or replacing downloaded budgets, with automatic failover during connection and sync
- Allowed cleartext HTTP for the configured local Actual server at `192.168.68.109` while retaining Android's cleartext block for other destinations
- Renamed the independent Android client from Actuali for Android to Actua
- Changed the application ID and Kotlin namespace from `com.azimulkabir.actuali`
  to `com.azimulkabir.actua`
- Added an original Material You-ready adaptive launcher icon with a monochrome
  themed-icon layer
- Updated project documentation while preserving credit to Actuali for iOS and
  Actual Budget
- Transaction notes now use a compact single-line field
- Budget groups, categories, account sections, and account rows have clearer Material hierarchy
- Availability pills in Plan view use tighter corners and aligned amount text
- Saving or cancelling an edited transaction returns to its originating account

### Migration

- Android treats Actua as a separate app from earlier Actuali for Android alpha
  builds. Synchronize and back up local changes before removing an older build.

## [0.1.0-alpha.3] - 2026-09-06

Third public testing release.

### Changed

- The working-balance summary in account details can now be collapsed while keeping the current balance visible
- Account balance details and notes now use the same compact typography scale as the Budget tab
- Added restrained Material motion for main-tab changes, detail navigation, search fields, and expandable account summaries

## [0.1.0-alpha.2] - 2026-09-05

Second public testing release.

### Added

- Account details now show working, cleared, uncleared, and reconciled balances
- Synced notes for accounts and budget categories using Actual's native notes data
- Credit-card account details with available credit, limit, current billing cycle, cycle spend, and payment due date
- Category rollover-overspending control and history-based quick assign suggestions
- Full split transaction entry and editing with per-line category, amount, optional payee, note, direction, remaining amount, line addition/removal, and collapse back to a normal transaction

### Fixed

- Transaction forms now scroll through fields and actions within the available screen and keyboard space
- Expense, Income, and Transfer selector labels are centered consistently
- Add mode now has an explicit Cancel action; Edit mode has working Save, Delete, and Cancel actions
- Split edits retain existing child transaction identities instead of unnecessarily replacing every line
- Existing split transactions can be safely converted back to standard transactions

## [0.1.0-alpha.1] - 2026-09-05

Initial public testing release.

### Added

- Native Jetpack Compose interface for Budget, Accounts, Add, Reports, and More
- Password connection to self-hosted Actual servers
- Remote budget selection, download, local SQLite storage, and offline access
- Actual-compatible encrypted CRDT synchronization with manual and background sync
- Budget overview, month navigation, category groups, collapsible rows, totals, progress bars, and editable budget amounts
- Persistent category and group hiding with hidden-category management
- Account balances, on-budget/off-budget grouping, monthly income/expense/net summary, and transaction browsing
- Full local transaction history with search and optional date grouping
- Expense, income, and transfer entry with searchable account, payee, and category fields
- Transaction editing, clearing, deletion, splitting, date pickers, notes, and calculator amount entry
- New-payee creation from transaction entry
- Long-press actions for accounts, groups, categories, and transactions
- Local backup, restore, retention, and pre-restore revert support
- Rules and scheduled-transaction backend processing
- Credit-card limits, statement cycles, due dates, cycle spend, and available-credit display
- Basic reports backed by local budget data
- Light, dark, and system appearance modes
- Configurable start page, decimal visibility, balance privacy, transaction grouping, and account summary
- Currency display options for None, BDT, USD, EUR, GBP, CAD, AUD, JPY, INR, CNY, SGD, AED, and SAR
- Optional symbol-only currency formatting
- App name and icon matching the original Actuali visual identity

### Known limitations

- This build is alpha software and should be used with tested backups
- The APK is debug-signed for sideload testing, not Play Store distribution
- OpenID Connect, custom proxy headers, advanced dashboards, bank-feed setup, and schedule-management UI are not yet included
- Some advanced entity merge, reorder, template, goal, and automation workflows remain incomplete
- Apple-only features from the iOS project are intentionally excluded

### Credits

- [Matt Farrell's Actuali for iOS](https://github.com/MattFaz/actuali) is the upstream behavioral and design reference
- [Actual Budget](https://github.com/actualbudget/actual) provides the underlying budgeting platform and source reference for CRDT behavior
- The Actuali icon was designed by [u/bdownz](https://www.reddit.com/user/bdownz/)

[0.1.0-alpha.1]: https://github.com/azimul-kabir/actua/releases/tag/v0.1.0-alpha.1
[0.1.0-alpha.2]: https://github.com/azimul-kabir/actua/releases/tag/v0.1.0-alpha.2
[0.1.0-alpha.3]: https://github.com/azimul-kabir/actua/releases/tag/v0.1.0-alpha.3
[0.1.0-alpha.4]: https://github.com/azimul-kabir/actua/releases/tag/v0.1.0-alpha.4
[0.1.0-alpha.5]: https://github.com/azimul-kabir/actua/releases/tag/v0.1.0-alpha.5
