# Actua backend parity

The original [Actuali for iOS project by Matt Farrell](https://github.com/MattFaz/actuali)
is the upstream behavioral reference for this independent Android port. A local
checkout may be available at `../actuali-ios/Actuali/Actuali` during development,
but must not be assumed by builds or tests. Android platform integrations
replace Apple-only APIs; portable financial semantics and Actual
protocol/database behavior should remain equivalent.

This is a reimplementation in Kotlin and Jetpack Compose, not a shared-code
build of the Swift application. See [README.md](README.md), [NOTICE.md](NOTICE.md),
and [LICENSE](LICENSE) for project scope and attribution.

## Version 1 boundary

Version 1 is a solid, usable Android budgeting client: password and OpenID/OIDC
server authentication, budget download/local storage, automatic and manual sync,
backup/restore, accounts/categories/payees, budget amounts and transfers,
transactions/transfers/splits, imported rules, scheduled transactions, category
targets, mobile reconciliation, synced report dashboards, Android credit-card
payment and scheduled-transaction reminders, home-screen widgets, and launcher actions. Every action
displayed in the release UI must work.

Features that still require substantial new financial semantics or external
integrations remain outside the current version boundary, including full
budget/cleanup automation authoring, bank-feed setup, general transaction
notifications/new-transaction detection, and background place monitoring.
Apple-only integrations are not Android backlog items and will never be ported;
where an Android equivalent exists, Actua uses the native Android integration.

## Ported and tested

Backend compatibility is audited against Actual Budget v26.9.0 at commit
`59fe126f637d858c061e1eeedbef5436c8f2225a`; see
[the detailed schema and protocol audit](docs/ACTUAL_26_9_COMPATIBILITY.md).
Actua 2.4.0 was then reviewed against Actual v26.11.0 at commit
`1766241e3f4b3c578e424c4fa15f1eb83c0da17d`; see
[the 26.11 compatibility review](docs/ACTUAL_26_11_COMPATIBILITY.md), which
lists what was ported, what was only checked by reading, and what is not ported.

- Saved Sankey reports in spent and budgeted modes as upstream's layered graph (payee, income category, account, budget, category group and category layers, the saved layer range, account transfers), with calendar-month envelope and tracking cells in budgeted mode ([report parity](docs/REPORTS_PARITY.md#sankey-sankey-card))
- Formula cards evaluate named transaction counts and budget dimensions over selected categories and months ([report parity](docs/REPORTS_PARITY.md#formula-formula-card))
- Budget archive validation, import, download, active selection, and export
- Password and OpenID/OIDC login through Actual's `/account/login` flow, including explicit
  login-method selection, browser authorization, a localhost-only callback listener,
  Actual session-token capture, recovery from an incomplete browser return without leaving the
  connection UI loading, and preservation of password login on mixed-mode servers; an expired
  or unknown session token (`token-expired`, `unauthorized`/`token-not-found`) forgets only the
  token and offers Sign in again for the same server, keeping downloaded budgets, keys and
  unsynced changes
- Server file lifecycle endpoints, including Actual-compatible blank-budget creation/upload
  and exact-name confirmed server deletion with local cleanup; itemized with upstream links,
  test evidence and filed divergences in [docs/SERVER_FILE_PARITY.md](docs/SERVER_FILE_PARITY.md)
- Local-only demo-budget lifecycle with fixed `demo` identity, current-schema recreation,
  no cloud registration, explicit sync rejection, and Connection & Data launch/reset flow
- Standalone (on-device, local-only) budgets without server connection; user guide and architecture
  in [docs/STANDALONE_BUDGETS.md](docs/STANDALONE_BUDGETS.md), with compatibility audit, subsystem trace,
  and regression test matrix in [docs/STANDALONE_COMPATIBILITY_MATRIX.md](docs/STANDALONE_COMPATIBILITY_MATRIX.md)
- Demo seed coverage for checking, savings, credit-card and off-budget investment accounts;
  six months of transactions; paired card-payment transfers; cleared/uncleared/reconciled
  states; category targets; rules; scheduled transactions; notes; and dashboard report data
- Editable primary/fallback server addresses with explicitly scoped private-LAN HTTP support and automatic failover without replacing local budgets; HTTPS connections trust manually installed user CAs (not just the system store), so a self-signed/private-CA certificate on a self-hosted server works without rooting the device; alternatively a single server certificate can be explicitly trusted per host in Actua after fingerprint review, with hostname verification still enforced; a PKCS#12 client certificate can be imported, or one already installed in the Android system keystore can be chosen (Actua keeps only its alias; the private key never leaves the system keystore), for servers that require mutual TLS (mTLS) and is presented on every Actual server request (not yet for WebDAV backups or Google Drive)
- User-defined custom HTTP headers (e.g. `CF-Access-Client-Id`/`Secret`) sent with every
  request to the Actual server, configurable from the Connection screen for servers behind
  an auth proxy; values are encrypted with the session token's Keystore key, and the server
  connection, budget encryption keys, trusted certificates and the client certificate are excluded from cloud backup and
  device-to-device transfer
- HLC, CRDT values/messages, protobuf sync protocol, Merkle tree, encryption; itemized with
  upstream links, test evidence and filed divergences in [docs/SYNC_PARITY.md](docs/SYNC_PARITY.md)
- Sync convergence loop and Android Keystore-backed credentials/keys; Actual's `_fullSync`
  loop limit, and classified `/sync` rejections (sync reset on the server, clock drift,
  decryption) that show an actionable message and are not retried by WorkManager
- Stored sync clock validation and legacy/epoch recovery from the message-log
  high-water mark, preserving pending edits and Merkle-guided restart recovery
- Atomic local row/message/clock persistence with log-derived incremental Merkle updates;
  full reconstruction remains available for sync and recovery, with rollback and
  cross-connection cache invalidation; see [the measurements and invariants](docs/MERKLE_WRITE_COST.md)
- Actual schema migrations required by current Android reads; schema, view, tombstone and
  archive parity is audited in [docs/DATABASE_ARCHIVE_PARITY.md](docs/DATABASE_ARCHIVE_PARITY.md);
  a budget last uploaded by an older Actual gets every missing upstream migration in id order in
  one transaction, and Actua-private migration ids are never recorded in `__migrations__`
- Budget opening uses one SQLite connection, with WAL and a busy timeout; current schemas avoid
  migration write transactions. Full read-model validation runs on the first repository open of
  each budget file in a process and again after migration or file replacement; downloads, imports
  and restores always validate their staged file. Failed checks never delete the local budget.
  The app opens repositories off the main thread, and each widget refresh pass shares its open
  repository and prepares the collection rows before the launcher requests them. Background reads,
  mutations and dispatched callbacks retain that repository until their blocking work returns;
  disposal rejects queued stale work and defers connection closure until every operation completes.
- Accounts, payees, category groups/categories, transactions, transfers, splits; account
  lifecycle, balances, groups, notes/preferences and credit-card data are itemized with upstream
  links, a synthetic balance cross-check and filed divergences in
  [docs/ACCOUNTS_PARITY.md](docs/ACCOUNTS_PARITY.md); payee create/rename/merge/delete, mapping
  resolution, transfer payees, picker ordering and locations in
  [docs/PAYEES_PARITY.md](docs/PAYEES_PARITY.md)
- Category and category-group create, rename, hide, delete, reorder, notes, carryover and
  `category_mapping` read paths are itemized with upstream links and filed divergences in
  [docs/CATEGORIES_PARITY.md](docs/CATEGORIES_PARITY.md)
- Every synced `preferences` key (honoured, ignored or overridden by a device-local setting), notes
  ids per entity, and amount/date formatting are itemized with upstream links and filed divergences
  in [docs/PREFERENCES_NOTES_PARITY.md](docs/PREFERENCES_NOTES_PARITY.md)
- Account reconciliation (cleared-balance comparison, locking, the adjustment transaction,
  unlocking, reconciled-row confirmations, `hide-reconciled-<id>` and `last_reconciled`) is
  itemized with upstream links and filed divergences in
  [docs/RECONCILIATION_PARITY.md](docs/RECONCILIATION_PARITY.md)
- Actual's account grouping: `account_groups` data is detected and the Accounts screen displays
  on/off-budget accounts nested under their configured group, ordered by the group's own sort order,
  with an ungrouped bucket for accounts left outside every group. Actua supports creating, renaming,
  reordering, and deleting account groups, as well as assigning accounts to groups in Add/Edit Account
  via CRDT messages, matching Actual v26.10.0. Deleting a group unlinks its accounts to ungrouped.
- Actual-compatible payee-location schema migration, complete-row reads, nearby ranking,
  500-metre deduplication, CRDT create/delete mutations, Android foreground permission,
  automatic picker suggestions, inline Nearby/Save actions, transaction recording, and
  synchronized picker/management deletion. Android 17+ uses session-scoped precise
  access; the synced schema and proximity rules are unchanged.
- Source-independent transaction-import candidates with local CSV, OFX, QFX, QIF, CAMT.053 XML, XLSX, and text-based PDF sources,
  configurable delimiter/column/date/sign mapping, reusable local profiles, bounded import
  history, review/edit/reject/bulk approval, normalized payee matching, malformed-row exclusion,
  stable ID deduplication (`financial_id`), explained existing/within-file duplicate warnings, and batched Actual-compatible writes;
  statement files shared or opened from other apps (`ACTION_SEND` / `ACTION_VIEW`, `content://` only) enter the same review before anything is written
- Read-only CSV export in the column layout of Actual's account export (`exportQueryToCSV`: split parent and lines, Reconciled/Cleared status,
  formula-injection guard) for an account register, for the rows a filter or search shows (by id, upcoming projections excluded) and for every
  Global Search match (the same query unpaged); amounts are exact two-decimal values from integer cents; see
  [docs/TRANSACTIONS_PARITY.md](docs/TRANSACTIONS_PARITY.md)
- Device-local app lock (Android biometric prompt or device credential, relock timeout) and a recents/screenshot privacy switch; neither is part of
  the budget or of any synced preference and no database, sync or Keystore storage changes (see [docs/APP_LOCK.md](docs/APP_LOCK.md))
- Dedicated Bank Sync management page (Accounts "+" → Set up bank sync, and Manage → Bank Sync):
  SimpleFIN setup token and GoCardless Secret ID/Key configuration, account discovery, linking a
  discovered account to an existing or newly created Actual account, and unlinking. GoCardless
  authorization opens the bank's consent flow in the browser; the user returns and taps "check
  accounts" to finish linking. Linking writes Actual's `banks` row referenced by `accounts.bank`
  (see [docs/ACCOUNTS_PARITY.md](docs/ACCOUNTS_PARITY.md) for recovering budgets linked by
  Actua 1.0.0–1.2.0). Pluggy.ai (Latin America) and Akahu (New Zealand) are supported the same
  way: their server secrets (`pluggyai_clientId`/`_clientSecret`/`_itemIds`, `akahu_userToken`/
  `_appToken`) are sent to `/secret` once and not kept on the device, accounts come from
  `/pluggyai/accounts` and `/akahu/accounts`, a link writes `account_id`, `account_sync_source`
  (`pluggyai`/`akahu`) and Actual's `banks` row, and rows download through `/pluggyai/transactions`
  and `/akahu/transactions` into the same normalization and matching pipeline (#1154). Pluggy.ai credentials can be
  stored server-wide or, for a server-backed budget, for that budget only: Actua sends
  `X-Actual-File-Id` (the budget's cloud file id) on `/secret` and the Pluggy.ai routes, as Actual
  does. Each linked account's Bank Sync toggles (import pending, import notes, import
  transactions, update dates, reimport deleted) and its payment/deposit field mappings
  (`custom-sync-mappings-<id>`) can be changed from Manage → Bank Sync.
- Groschen only: local budgets always use device-side Pluggy, even with an Actual session saved
  for another budget. The demo does not offer bank connections. For server-backed budgets the device
  route takes precedence when credentials are saved on the device or there is no connected server.
  In device mode the app calls `api.pluggy.ai` itself (`/auth`, `/items`,
  `/accounts`, `/v2/transactions`) and builds the same JSON `/pluggyai/accounts` and
  `/pluggyai/transactions` return, translated from Actual's `app-pluggyai.ts`; the rest of the
  pipeline (normalization, rules, matching, writers) is unchanged. Primary-profile bank links keep
  `account_sync_source = 'pluggyai'` and Pluggy's unmodified account ID, as in 0.6.0.
  Groschen 0.7.0 allows two device-side application credential sets in one budget. Selecting a
  profile edits its configuration; discovery and sync use the origin of each linked account.
  Secondary links use `groschen-p2:<appTag>:<accountId>` (or
  `investment:groschen-p2:<appTag>:<investmentId>`). The application tag is not a credential.
  Only the raw provider ID goes to the matching Pluggy application. A verified device link follows its application across slot changes; a verified server-origin link stays with Actual even if device credentials are later added. A legacy raw link in a server-backed budget that also had a device profile cannot establish which side owned it: sync pauses until it is explicitly linked again to the same ledger account. Removing a link does not delete its imported history. Replacing/removing that
  application does not route old links through the primary application or the Actual server.
  A failing profile does not prevent the other from returning accounts. Budget data remains
  portable; the Actual server does not implement the secondary profile's sync IDs. Other providers still need the server; in a local budget they report so.
  Difference: on the device a bank account's balance (starting balance and `balance_current`) is the
  larger of `balance` and `bankData.automaticallyInvestedBalance`, or the reading documented for the
  bank or chosen by the user (`groschen-invested-relation-<accountId>`). Groschen 0.2 and 0.3 used
  their sum, which could count the same money twice. Actual's server uses `balance` alone.
  Groschen only: device-side discovery also lists each item's active investments (`/investments`,
  e.g. Mercado Pago's cofrinhos). They link with `account_sync_source = 'pluggyai'` and
  `account_id = 'investment:<id>'` in the primary profile (secondary format above); their rows come from `/investments/{id}/transactions` (CREDIT
  in, DEBIT out) and their balance is the investment's current value. Actual's server does not know
  that id, so in Actual only those accounts fail to sync; the budget itself stays compatible.
  Groschen 0.3: the Pluggy category (`categoryId`, `category`) is read from each row's stored
  `raw_synced_data`; the user's map is the synced preference `groschen-bank-category-map` (JSON
  `{pluggyCategoryId: budgetCategoryId}`) and is applied on insert, after rules, to uncategorized
  on-budget non-transfer non-split rows only. Statement words for cofrinho recognition are the synced
  preference `groschen-cofrinho-keywords` (JSON array). Actual ignores both preferences. The
  "rendendo" figure (`automaticallyInvestedBalance`) is kept only on the device
  (`groschen_invested_balance`), outside backups and diagnostics.
  Groschen 0.4 (device mode only; see [docs/MERCADO_PAGO.md](docs/MERCADO_PAGO.md)): `/bills`, `/loans`,
  `/consents` and `/accounts/{id}/balance` are also read. The bank's `providerId` narrows the fuzzy
  matches, a pending row's `raw_synced_data` is replaced once when it posts (Actual keeps the first
  copy), and an estimated yield row is deleted when the bank lists the yield. Cofrinho, refund and
  balance choices are synced rows of `preferences` with a `groschen-` id, which Actual ignores. Bank
  snapshots and sync history stay on the device. No table or column was added.
  Groschen 0.7.0 recognizes Nubank and Itaú and groups each panel by institution and profile.
  Account, consent, investment and bill fields depend on the connector and granted scopes. A
  missing value is not a zero; used credit is not an issued statement. Itaú's bank balance
  includes its automatically invested portion; a potentially overlapping position is not an
  additional asset until it can be distinguished. A generic Brazilian deposit product name is
  not evidence of a named Nubank Caixinha. These are interpretation rules, not certification
  against live accounts. In 0.8.0, a device Pluggy import ignores a row with a mismatched
  account identifier. A missing or unusable amount/currency is not assumed to be zero BRL.
  Use one local profile per Pluggy application, not per financial institution: Nubank and Itaú
  can share a profile when their Item IDs belong to the same application. Retained historical
  product data must belong to the same verified source, and a stale bill does not establish payment.
  Groschen 0.4.1: `bankData.reservedBalances` becomes one cofrinho each. Their balance history
  (`groschen-cofrinho-history-<key>@<YYYYMM>`), identity (`groschen-cofrinho-seen-<key>`), the user's
  answers and the list order are more `groschen-` rows of `preferences`. Credit contracts are read only
  and never become transactions.
  Groschen 0.4.2: report widgets of income and spending leave out uncategorized rows the bank names as
  cofrinho moves or transfers of the same holder, which Actual counts by sign; categorized rows, net
  worth and forecasts are untouched, so the same dashboard may show other totals in Actual (see
  [docs/CLASSIFICACAO_FINANCEIRA.md](docs/CLASSIFICACAO_FINANCEIRA.md)). A budget without saved formats is
  shown with Brazilian ones in pt-BR; nothing is written.
- Enable Banking (EU banks) bank sync, which graduated out of Actua's former experimental switch
  (#1154; upstream still gates it behind its `enableBanking` flag)
  ([`59fe126f`](https://github.com/actualbudget/actual/tree/59fe126f637d858c061e1eeedbef5436c8f2225a),
  `sync-server/src/app-enablebanking`, `loot-core/src/server/accounts/app.ts`): always shown in Bank Sync. The Application ID and private key are sent to the server's `/enablebanking/configure` (not kept on
  the device), the user picks a country and bank (`/aspsps`), authorizes it in the browser
  (`/start-auth` with `<server>/enablebanking/auth_callback`, then a long `/poll-auth`), and links a
  returned account to an existing or new Actual account. A link writes `accounts.account_id`,
  `account_sync_source = 'enableBanking'` and one `banks` row per account (`bank_id` = account id,
  named for the institution), as Actual's `linkEnableBankingAccount` does. Transactions download
  through `/enablebanking/transactions` into the same importer as SimpleFIN/GoCardless;
  `ITEM_LOGIN_REQUIRED` is stored as `reauth-required`. The account-level
  "import pending" option is sent to the server with each download and applied to the rows
  and the opening balance. Not covered: business (non-personal) bank accounts (Actua always authorizes as personal),
  and testing against a live Enable Banking application.
- Server-hosted SimpleFIN and GoCardless transaction download for linked accounts, triggered by
  pulling down the Accounts list (all linked accounts) or a single linked account's register.
  Imports preserve provider IDs, pending/cleared state, integer cents, rules, CRDT mutation
  logging, per-account status/last-sync fields, exact-ID deduplication, and Actual's bank-sync
  fuzzy matching (same amount within 7 days, including rows already imported under a different
  provider ID); a row downloaded again under a stored ID updates the stored row as Actual's
  `reconcileTransactions` does (#1001). Downloads get Actual's 5-minute bank-sync read timeout; a
  timeout is stored as `timed-out`, an account left out of a SimpleFIN batch as `account-missing`,
  and other download errors as `failed`, as in Actual. A feed error (`data.error`) is stored as `failed`. Accounts linked through a source Actua
  doesn't know are named as unsupported and their stored status is left to Actual. Parity matrix:
  [docs/BANK_SYNC_PARITY.md](docs/BANK_SYNC_PARITY.md). Rows are normalized as in Actual's
  `normalizeBankSyncTransactions` (#1002), except that two different rows sent under one provider
  id are skipped rather than guessed at. An account's first sync writes Actual's starting-balance
  row, and later syncs store `balance_current` (#1003). Linking writes `banks` rows as
  `findOrCreateBank` does (#1004), and unlinking clears Actual's cells and removes an unused
  GoCardless requisition (#1005). Per-account sync preferences set in Actual are honoured, but
  can only be edited in Actual (#1006). Each account's download and each imported file is written
  as one CRDT batch, with transfer legs and Actual's sort order (#1007). File import title-cases
  payee names (captured, shared and Tasker rows keep their case, as bank sync does, #1092) and marks rows cleared by default, a choice remembered per budget (#1008, #1529), and it updates a matching transaction
  within seven days instead of adding a copy (#1009). As Actual's `newTransactions` and
  `updatedAccounts` do, the transactions a sync adds (not matched or updated rows) are marked: the
  Accounts list shows "N new from bank sync" and the register highlights them until the account is
  left, and a sync that adds rows to one account offers **View** (#1066). These marks are
  device-local per budget and never synced.
- Optional **Sync banks when opening the app** (Manage → Bank Sync, device setting, off by default,
  #1763): after the app-open budget sync, linked accounts whose `last_sync` (shared with Actual and
  other clients) is older than 30 minutes are downloaded through the same importer. Actual's own
  cooldown is not read; Actua uses a fixed 30 minutes.
- On-device financial-message parsing for explicitly pasted/shared text and opt-in future
  notifications from an explicit allowed-app list, with configurable debit/credit terms, amount/date/reference/payee extraction,
  confidence labels, last-digit account hints, bounded normalized-candidate storage, and deletion
- Opt-in, token-protected broadcast intent and Tasker plugin action ("Queue transaction") for
  Tasker and other automation apps that add pre-parsed transactions to the same review queue; they
  never write to the budget directly; an optional notification per captured transaction offers
  Review, or a one-tap Import of that row through the normal import path when its account is known.
  Queued rows each pick an account, pre-filled from their hint, the account remembered for that
  card or source, or a device-local default account, with "Account for all" for the rest; the
  queue is reachable from the Accounts header, a badge on the Accounts tab and a "Review captured"
  launcher shortcut (see [docs/TRANSACTION_IMPORTS.md](docs/TRANSACTION_IMPORTS.md)). In
  Groschen 0.8.0, a captured row without a known budget identity (including legacy captures)
  requires explicit review, not automatic import. The local-only table
  `groschen_local_capture_receipts` stores opaque queue identifiers, not financial data or
  provider FITIDs. Receipt reservation and ledger writes commit in the same transaction.
  Receipts survive database backups/exports and are not Actual wire messages.
- Local capture can apply ordered global or app-specific regex patterns to expanded notifications,
  pasted text, and authenticated automation text before falling back to the built-in parser.
  Settings supports previewing and exchanging pattern-only JSON. An automation can use its
  existing source extra to select a pattern by package name. Candidates still enter the existing
  import/review path without changes to budget storage or sync.
- Single-page Add/Edit transaction form where the amount's sign selects expense or income and
  choosing an account as the payee makes a transfer, backed by transaction form planning and
  atomic transaction mutations, including split
  creation, child-preserving edits, opposite-direction lines, transfer lines in split transactions (creating reciprocal partner transactions in the destination account), and collapse to a
  standard transaction; transfer drafts can reverse their source/destination
  accounts before save, and post-save feedback is an animated balance-impact card showing the
  saved category's account balance before → after the save. Transaction, transfer and split
  semantics are itemized with upstream links and filed divergences in
  [docs/TRANSACTIONS_PARITY.md](docs/TRANSACTIONS_PARITY.md)
- Multi-select mode in Transactions, entered via long-press (pre-selecting that
  transaction) or the existing selection entry points, with a floating selection
  bar exposing Categorize and Label as always-visible icon actions and Edit
  (single selection), mark cleared/uncleared, delete, link to schedule, unlink
  schedule, and single-selection view schedule in a 3-dot overflow menu;
  Categorize/Move apply through the existing `saveTransaction` write path and
  Label appends a `#tag` to each selected transaction's notes
- Query-level transaction status filters (Uncategorized, Uncleared, Cleared,
  Reconciled) mapped to database-layer SQL and surfaced as a Transactions FilterChip row
- Zero/reflect budget month calculations, carryover, To Budget, buffered
  hold-for-next-month writes, and exact-cent writes; every month cell is checked against Actual's own
  engine on a synthetic budget, with actions and filed divergences in
  [docs/BUDGET_PARITY.md](docs/BUDGET_PARITY.md)
- Synced account/category notes, per-account working/cleared/uncleared/reconciled
  balances, and category rollover-overspending preferences
- Shared compact calculator-style amount entry for budget and transaction writes,
  including complete expression display and predictable operator backspace editing, with
  + − × ÷ and = keys; the number after × or ÷ is a plain decimal factor, as in Actual's
  arithmetic amount input
- Local backup snapshots, CRDT stripping, retention, validated document-picker import,
  restore, and one-shot revert; snapshots list only Actual's migration ids so Actual accepts
  them, and use `VACUUM INTO` based on the device's SQLite version (3.27+), not its API level.
  Groschen 0.8.0 rejects an explicit local-budget or cloud-file identity mismatch before
  replacing live files or creating a recovery point. In-place restore preserves the live
  cloud-file identity and encryption-key reference, clears the sync group and last-upload
  state, and replaces rather than merges the ledger. A legacy archive without a cloud-file
  identifier does not replace the active cloud identity. Importing a compatible archive
  adds it to the managed backup list without changing the live ledger; it also requests
  folder mirroring and configured Google Drive/WebDAV backups.
- Rule JSON parsing, schema translation, ranking, condition/action evaluation,
  named-payee resolution, template and formula actions (including transaction-relative
  `BALANCE_OF` context), atomic rule-generated splits, live form previews, and rule application for incoming transactions,
  including transfer drafts matched through the destination account's canonical transfer payee;
  ports Actual's `shouldApplyRuleChange` precedence so an explicit user-picked category survives
  a matching rule while an empty/inferred category is still filled in
- Rule list/search/editor UI and Actual-compatible CRDT create, update, and
  delete mutations for supported condition and action schemas, split action authoring and formula parent-field access, live matching transaction count and preview, and "Apply rule now" bulk re-application across existing transactions, with protection
  for schedule-owned rules; see [docs/RULES_PARITY.md](docs/RULES_PARITY.md) for the audited
  condition/action/ranking behavior and its implementation boundary
- Actual-compatible canonical tag data model, colored `#tag` rendering consistent across
  transaction list/detail surfaces, notes autocomplete (including live highlighting of
  recognized tags as they're typed, before the transaction is saved), native
  tag create/edit/delete/color/hidden management, and tap-a-tag transaction discovery,
  synced from Actual's tag dataset; see [docs/tags.md](docs/tags.md), whose parity matrix and
  tag-parsing corpus test list the filed divergences
- Timezone-free schedule day math, upcoming windows, lifecycle status, and
  transaction occurrence matching; see
  [docs/SCHEDULED_TRANSACTIONS_PARITY.md](docs/SCHEDULED_TRANSACTIONS_PARITY.md) for the
  itemized upstream parity audit
- Searchable Scheduled Transactions UI with new-schedule creation,
  paid/due/upcoming/missed/completed status, completed-history visibility,
  recurrence skipping, restart/completion, deletion, and linked transaction
  history/unlinking through the existing CRDT write path, plus Edit as rule to open a
  schedule's own rule in the rule editor and return to the schedule
- Daily/weekly/monthly/yearly schedule recurrence, monthly day/nth-weekday
  patterns, bounded endings, weekend solving, skipping, and previews, with a
  dedicated Android repeat editor for all supported options
- Schedule-owned condition extraction/build/merge with custom-rule preservation,
  amount-action synchronization, JSON paths, and value conversion
- Postable/forecast schedule database projection, effective next-date selection,
  payee mapping, closed-account filtering, duplicate-row defense, and payment dedup query
- Automatic schedule posting, catch-up loop, linked-transaction deduplication,
  recurring next-date CRDT advancement (including manual posting on the due date),
  daily per-budget gate, and dirty-pass retry
- Inclusive schedule list projection (including broken/completed/manual rows),
  custom-rule detection, paid-state lookup, and unique-name checks
- Schedule create/update/delete/next-date/complete write planning and generic
  CRDT persistence, including repair of missing rule and next-date rows and local JSON paths
- Schedule discovery transaction filtering, recurrence sweeps, matching, ranking,
  payee deduplication, create-form projection, and selectable Find Schedules UI
- Dedicated **Bills & Calendar** Automation destination, reusing the monthly recurring/card-bill
  calendar, due-date projection, paid-transaction matching, status totals, filters and safe schedule actions
- **Manage** bottom-tab hub for Automation, transaction/data tools and financial setup, with
  general preferences behind a Settings gear and automatic migration of legacy More start-page values
- **Home** first-class root destination, shown as a bottom tab when enabled in Settings → Tab Bar (the default
  bar is `Budget | Accounts | Add | Reports | Manage`, with Home, Transactions and Bills available to add); a financial command center with Ready to Budget,
  Favorite Categories, Favorite Accounts, Upcoming, This Month, Reports and Recent Activity sections,
  each routing into the existing authoritative screen/calculation rather than duplicating it. Favorite
  category cards open their category details directly, and This Month shares Accounts' category-aware
  cash-flow calculation so on-budget transfers and uncategorized rows are excluded. Reports remains
  reachable from Home and Manage, and can additionally be shown as its own bottom tab
- The bottom tab bar is by default a floating pill that can optionally slide away while scrolling (off by default) and, on Android 12 and newer, blurs what
  scrolls under it unless "Blur behind the tab bar" is off (both device-local; Manage → Appearance).
- Customizable bottom tab bar (Settings → Tab Bar), mirroring the Home dashboard customization
  pattern: drag or up/down-arrow reorder, per-tab show/hide with Manage pinned and required and a
  3-5 visible-tab range enforced instead of silently no-oping, an optional "+ Add" pseudo-tab that
  opens Add Transaction from the bar (suppressing the floating Add Transaction button on tab roots
  and a drilled-into account or budget category while it's enabled), and Restore Defaults; stored as
  a versioned, migration-safe local UI preference
- The Income and spending home-screen widget (this month's income, spending and what is left with the savings rate, and the last six months as paired bars drawn into a bitmap) counts each month with `SavedReportEngine.monthlyCashFlow`, which the Income vs expenses report now also uses for its totals (`cashFlowRows` and `splitIncomeAndExpenses`): income categories against everything else, transfers between same-status accounts and off-budget accounts left out, refunds netted against their side. The Cash Flow dashboard card counts by the sign of each amount instead, so it can differ from this widget where a refund or an income-category outflow is involved; the widget follows Income vs expenses. It reads the shared report data cache, shows calendar months (the device-local month start day is not applied), and respects hide balances (no amounts, savings rate or spoken text), and tapping opens Reports
- The Spending trend home-screen widget (the last six months of spending, drawn as a bar chart into a bitmap) counts spending with the same code as the synced Spending dashboard widget, `CoreReportEngine.spendingTransactions` and `spentInMonth` (not deleted, not an off-budget account, not an income category, so an on-budget transfer leg counts as in the PWA), so it always agrees with Reports; amounts and labels respect hide balances, and tapping opens Reports
- The Report card home-screen widget shows one synced dashboard card as a single value, computed by `CoreReportEngine` for just that card over its saved settings and time frame, so it agrees with Reports. It offers the kinds with one headline value (Summary, Formula, Net Worth, Age of Money, Spending and Crossover); the other kinds are not offered. Money respects hide balances and hidden decimals, and the widget is read-only
- Split rule authoring supports formula amounts using the existing Actual-compatible rule evaluator,
  including prior account balances through `BALANCE_OF` and transfer payees for principal lines.
- Saved Actual custom reports and custom report builder through a shared Actual-compatible aggregator (donut and per-interval charts, device-local total/average-per-period summary, viewer-side date/account filter, drill-down to transactions); custom report creation and editing, and dashboard widget/page authoring via CRDT mutations; see `docs/REPORTS_PARITY.md`
- Dashboard pages can move between budgets through Actua's versioned JSON template. Templates carry
  card layouts, linked custom-report definitions, and names for referenced entities. Import adds a new
  page using the existing Actual-compatible rows and reports references that could not be matched.
- Synced report dashboard charts (Net Worth, Balance Forecast, Age of Money, Crossover, Budget
  Analysis, Monte Carlo, Cash Flow, Income/Expense, Calendar, Sankey, donut and bar graphs) are drawn
  with a shared Compose chart toolkit: smooth lines with axes, tap-or-drag tooltips, tappable bars,
  slices, nodes and days that open their transactions through a `DrillDownQuery` resolved on demand,
  a Calendar with month swipe and a per-day category breakdown, Budget Analysis bars (budgeted,
  spent, overspending) with a balance line, a Monte Carlo fan chart, and a full-screen view per card
  with a viewer-side time range (recomputed for the view only, never written back to the widget) and
  a data table. Budget Analysis points gain `overspendingCents` (Actual's `overspendingAdjustment`)
  and Monte Carlo points gain 10th/25th/50th/75th/90th percentiles; every existing figure is
  unchanged and the app's synthetic Overview page is unaffected. See `docs/REPORTS_PARITY.md`
- Scheduled transactions projected as unposted due, upcoming and missed rows (missed ones marked) in the Transactions tab and account registers, excluded from balances and search, matching Actual's preview transactions; tapping one offers Actual's Post transaction, Post transaction today, and Skip next scheduled date (recurring) or Mark as completed (one-off) actions through the existing schedule CRDT write path
- Home section customization (show/hide optional sections, drag-to-reorder, restore defaults) as a
  versioned, migration-safe local UI preference; reordering mutates in-memory state during the
  gesture and persists once on drop, not per row crossed
- App-wide device-local favorites for categories, accounts and report dashboards (`FavoritePreferences`,
  scoped per budget), shared by the Budget Favorites filter (composes with existing Budget filters),
  Home's Favorite Categories/Accounts/Reports sections, and the home-screen Favorites widget. This is
  intentionally local UI preference state, not a synced Actual field, and hidden/deleted/closed
  entities are filtered out of every surface that reads it
- Account, category, and category-group rename/close/hide long-press actions
  wired through CRDT mutations and immediate UI refresh
- Closing an account follows Actual's `closeAccount` in one CRDT batch: bank sync is unlinked
  first, an account with no transactions is deleted, a non-zero balance must move to another open
  account as a `Closing account` transfer dated today (categorized for on- to off-budget), and
  force close deletes the account, its transfer payee and its transactions while detaching the
  other transfer legs. Reopen only clears `closed`. Unlike Actual, closing does not also delete an
  unused GoCardless requisition on the server, and the closing transfer skips transaction rules
- Category deletion through Actual-compatible tombstone mutations, with existing
  transactions safely falling back to uncategorized
- Account/category/group creation with Actual transfer-payee, opening-balance,
  mapping, duplicate-name, and sort-order behavior, including a type picker on
  account creation and a "Change account type" action allowing `type` in the
  accounts CRDT field allowlist
- Entity mutation core completed for account deletion, category-group deletion,
  ordinary-payee deletion/merge, category reorder, and category-group reorder. All
  writes use synced CRDT messages; payee merges point `payee_mapping` at the target, including
  mappings from earlier merges into a source, before tombstoning source payees, and
  transaction reads (reports, filters, schedules, bank sync) resolve merged payees and
  categories through `payee_mapping`/`category_mapping`, as do rule condition and action ids
  (upstream `migrateIds`). Transaction-form saves run Actual's category learning, honouring the
  synced `learn-categories` preference and `payees.learn_categories`. The payee
  writers back Manage → Payees (rename, merge, delete, favorite, category learning); see
  [docs/PAYEES_PARITY.md](docs/PAYEES_PARITY.md); account deletion
  tombstones its owned transfer payee; transfer payees cannot be independently deleted or merged; group deletion
  tombstones its categories before the group; and reorder uses Actual-compatible
  shove sort orders. Destructive UI remains opt-in only where a safe confirmation
  flow is present.
- Dedicated **Reorder Categories** screen (Manage > Categories) surfaces the category
  and category-group reorder mutation core with drag handles plus up/down buttons as
  a non-drag accessible alternative; categories can be dragged or moved between
  expense groups (adopting the destination group's income/hidden flags, mirroring
  category creation), while the income category group's position stays fixed
  per Actual semantics. Hidden groups/categories remain visible and reorderable
  in the list so ordering cannot be corrupted while hidden.
- Category context actions for budget editing, month/all transaction lists,
  paired budget transfers/overspending coverage, and reversible hide/show
- Android system-back integration for detail screens and bottom-tab history;
  canonical iOS settings hub entries are visible with incomplete destinations disabled
- Android WorkManager replacement for iOS lifecycle sync: network-constrained
  foreground, post-mutation, and periodic jobs; encrypted budgets; bounded retry;
  post-sync schedule posting/re-push; periodic local backup; five-second same-budget
  foreground/background completion coalescing; and active-screen refresh signaling
- Android home-screen widget snapshot generation from the selected local budget, including
  budget overview, configurable category and account rows, privacy-aware amount formatting,
  post-write/post-sync refresh, and transaction-entry deep links
- Read-only upcoming-schedules widget reusing the existing schedule status/effective-date
  pipeline, with overdue-first ordering, a per-instance configurable 7/14/30-day period,
  privacy-aware amount formatting, a compact layout for small sizes, and a Scheduled
  Transactions deep link; no financial mutation is reachable from the widget
- Android launcher long-press actions for preselected expense, income, and transfer entry, search,
  and Review captured
- Manual Sync Now plus live idle/running/error, trigger, duration, last-success,
  last-app-open-refresh, and last-background-refresh status in Connection & Data
- Dedicated backup manager with private archives, independent app-background creation,
  retention, archive export, optional Storage Access Framework folder mirroring,
  optional Google Drive backup and restore with client-side authenticated AES-256-GCM encryption
  and zero-proprietary-SDK PKCE OAuth (RFC 8252; see [docs/GOOGLE_DRIVE_BACKUP_FEASIBILITY.md](docs/GOOGLE_DRIVE_BACKUP_FEASIBILITY.md)),
  restore, and one-shot pre-restore revert
- Optional WebDAV backup and restore (Nextcloud, ownCloud, NAS) with the same ACTUABKP
  encryption; manual backup, list and restore so far, see [docs/WEBDAV_BACKUPS.md](docs/WEBDAV_BACKUPS.md)
- Foreground sync refresh and visible mutation failure reporting through Android snackbars
- Explicit pull-to-refresh for the Transactions view, plus a loading state while switching
  budgets so stale content is not presented as the newly selected budget; both remain
  read-only refresh paths until an existing writer is invoked
- Decimal places, number and date formats, currency, currency symbol position and spacing
  (`currencySymbolPosition`, `currencySpaceBetweenAmountAndSymbol`) and balance masking follow the
  budget's synced Actual preferences by default ("Same as budget"), with a device-local override for
  each. Format overrides are kept per budget; hiding balances is device-wide. Amount entry fields place the symbol the same way as displayed amounts
- Budget Table, Plan and Home favorites show an icon for a category's single supported automation
  type, with its name available to accessibility services. The device-local "Show goal icons"
  option hides these badges and the funding indicators.
  Underfunded expense balances show a ring with an accessible funded percentage. It uses the
  assigned amount for synced monthly goals and the balance for Actua's balance-based targets.
  A checkmark takes its place once funded. Envelope income balances use their usual sign-based
  colors. See [Actual #9297](https://github.com/actualbudget/actual/pull/9297).
- Device-local month start day (Settings → Dates & schedules, per budget, never synced; Actua-specific, Actual
  has no such setting): Home and Accounts monthly summaries, a custom report's month presets
  (This month, Last month, Last N months) and the Summary, Cash Flow and Spent Sankey cards' default
  ranges use pay periods instead of calendar months. A saved month-shaped time frame (last month or
  a sliding window of months) on the Summary, Cash Flow and Spent Sankey cards follows them too, with
  one Cash Flow bar per pay period. Spent Sankey also applies pay periods to fixed ranges saved with
  month bounds and to the expanded report's month presets. Stored report and widget settings stay
  intact. The default month-start rule, Budgeted Sankey, Spending, Budget Analysis and Calendar use
  Actual's calendar months. A start day that lands on a weekend day can move
  to the previous or next working day (configurable weekend days, Saturday and Sunday by default,
  e.g. Friday and Saturday); holidays are not considered. The same weekend days change where a
  schedule that skips weekends is shown as due (Schedules, Home, upcoming rows, the bills calendar,
  the widget and reminders), derived on read from the stored `next_date`. The synced `next_date`
  and the status-changing writes (post, skip, complete) stay Actual's own Saturday/Sunday results,
  so clients never disagree about stored schedule state. A posted transaction takes the shown date
  (its date is ordinary transaction data) only while it still counts as paying the stored occurrence:
  exact-date and auto-posting schedules, which match from the stored date, keep Actual's date.
  A device-local, per-budget list of holidays (Settings → Dates & schedules → Holidays, never synced) is skipped
  like weekend days by the month start adjustment and by the schedule display and posting above;
  no holiday calendar is bundled.
- Per-budget device-local quick-access favorites for categories, accounts, and report dashboards;
  these are intentionally not synced because Actual has no favorite fields. Budget's Favorites
  filter composes with the other category filters, and the Favorites widget reads the same
  category pins while safely omitting hidden or deleted rows.
- Reversible category/group hiding with explicit unhide actions while hidden rows are shown
- Exact-cent account, category, transaction, summary, and transaction-entry presentation;
  hiding decimals never changes stored values
- Real database-backed Budget overview and category-aware Accounts monthly income/expense/net
  totals that exclude transfers and uncategorized cash flow and classify split portions individually
- Actual income/source-of-funds categories rendered as the final Budget section,
  with received totals and income-safe contextual actions
- Persistent table and availability-focused Plan budget presentations
- Ordinary category bars show spent / (absolute spending + positive available balance),
  including carryover, with shared status colors and accessible spending labels across Plan,
  table, and details. This follows [Actuali `ffd527a6`](https://github.com/MattFaz/actuali/blob/ffd527a6c27c3dbc7a8e32f55ec1650106f0dba5/Actuali/Actuali/Models/Budget.swift#L154-L185).
  Actua deliberately retains balance-funded progress for goal-only, save-by-date, cover-schedule,
  and synced long-goal targets; monthly goal cells do not change ordinary spending progress.
  Save-by-date and cover-schedule targets only use balance progress when they are the
  category's only funding automations; mixed with a spending automation (e.g. from history)
  the category keeps the spending bar. A long-term goal always uses balance progress, as
  Actual sets `long_goal` only for `goal` templates ([`category-template-context.ts`](https://github.com/actualbudget/actual/blob/7f74953a5422c480e09175013ff872b9fd29500b/packages/loot-core/src/server/budget/category-template-context.ts#L455-L466)).
- Budget category view filters (Overspent, Underfunded, Overfunded, Money Available) as a
  persisted FilterChip row alongside the existing hide-fully-spent and show-hidden filters
- Working previous/next budget month navigation, with reads and budget writes scoped to the selected month,
  limited to Actual's budget range (3 months before the earliest transaction to 12 months after the
  current month), which is also where the month walk starts (`getBudgetRange`)
- "Copy last month's budget" Budget screen action that copies the previous month's budgeted
  amounts for visible expense categories (and visible income categories for tracking budgets)
  into the selected month, leaving hidden categories and groups unchanged
- The budget type (envelope or tracking) is Actual's synced `budgetType` preference. Changing it from
  the Budget tab's menu (Budget type) asks for confirmation first, saying it applies on every device. The Budget tab's menu
  lists the local budgets to switch between (shown with more than one), and Settings > Manage no longer
  has its own active budget picker
- Actual's remaining budget actions (`budget/actions.ts`): preview-first "Set budgets to 3/6/12-month
  average" for the month, and per category: copy last month's budget, set to a 3/6/12-month average,
  copy to the rest of the year; envelope income "Hold automatically" (income carryover) and resetting
  every income hold for one month (`resetIncomeCarryover`)
- App-wide display currency selection (including no currency), symbol-only mode,
  and decimal-place presentation
- Category Spent amounts open the matching category transactions for the selected month
- Category details with notes, rollover overspending, and six-month history-based quick assign
- Actual-compatible UI-managed category targets for monthly spending, fixed monthly saving,
  save-by-date, refill-to-cap, weekly spending, recent-spending averages, and exact prior-month
  copy targets; target-aware
  Auto Assign; preview-first whole-budget application of supported targets in upstream priority
  order with multi-contribution, refill-cap and available-funds handling, safe Apply versus
  explicit Overwrite behavior, and one CRDT mutation batch;
  multi-automation list editing and atomic `goal_def` replacement for fully supported UI-managed
  definitions; goal-only balance targets with atomic budget/goal writes; weighted remainder
  distribution after ordinary priorities; current-month available-funds, all-income, and exact
  income-category percentage contributions selected from a real picker over the budget's actual
  income categories (round-tripped without being silently discarded on decode); exact prior-month
  copy targets; signed increase/decrease adjustment modifiers for Cover schedule and From history
  (average and average of previous weeks) automations, with the weekly average read from daily on-budget
  spending; note-managed refresh with source preservation, loss-aware parse failure
  handling, and safe read-only disclosure of advanced templates
- Notes-managed month-end cleanup source/sink/overspend groups: cleanup-group identity
  resolution and orphan tombstoning, group-scoped and global weighted sink distribution with
  deterministic cent-preserving allocation, general overspend auto-fill, a preview-first
  "Month-end cleanup" whole-budget action, one atomic stale-checked CRDT budget/goal batch on
  confirmation, idempotent reapplication, and explicit disclosure of unparseable cleanup
  definitions; see [the audited behavior and staged boundary](docs/BUDGET_AUTOMATION_PARITY.md)
- Preview-first "Set budgets to zero" whole-budget action (upstream `setZero`), resetting every
  non-income category's budgeted amount for the month (and income categories in tracking
  budgets), including hidden categories, via the same atomic CRDT batch as the template and cleanup actions
- Exact schedule-template reference codec (`scheduleId`/`name`) with explicit read-only
  disclosure for unresolved rows; resolved schedule funding now uses the existing recurrence
  projection, completed/past handling, amount-range midpoint, priority validation, Ready to Budget
  clamping, preview-first review, and atomic confirmation path
- Account details with notes (hideable app-wide, along with category notes, via a global
  "Notes" toggle under Display settings) and an always-visible three-column Cleared / Balance / Uncleared
  balance header matching the Actual PWA layout, with Reconciled (and, for credit cards,
  Available credit / Credit limit) behind a collapsible toggle
- Optional per-account "Running balance" register display computed from the account's full
  transaction history, including transfers, splits, and the opening balance
- Full mobile account reconciliation with bank-balance comparison, difference display,
  uncleared-transaction review, optional cleared adjustment, and atomic CRDT locking
  of every cleared stored row including split parents and children, stamping Actual's
  `last_reconciled` in the same batch and showing when the account was last reconciled; the
  adjustment runs through the rules like Actual's, and a bank-synced account offers Actual's
  "Use last synced total" from `balance_current`
- Actual's reconciled-row guards: reconciled rows show a lock that unlocks them after Actual's
  `unlockReconciled` confirmation, bulk cleared edits skip them, the editor shows a locked
  Reconciled toggle, edits keep a reconciled row cleared, moving one to another account clears
  `reconciled`, and saving or deleting a reconciled row (or a transfer whose other leg is
  reconciled) asks first with Actual's `confirm-transaction-edit` texts, in the editor and the
  bulk actions
- Merging two selected transactions like Actual's `transactions-merge`: same account and amount,
  the bank import (then the imported payee, then the earlier date) is kept and fills its empty
  fields from the other, a dropped split's lines move to the kept row, and transfer links are
  carried or both transfers' other legs merged, all in one CRDT batch
- Make transfer for two selected transactions like Actual's desktop action (`validForTransfer`):
  different accounts, amounts that cancel out and neither already a transfer; both rows take the
  other account's transfer payee, link to each other and lose their category in one CRDT batch,
  keeping dates, cleared/reconciled state and import data. Split rows are refused (#748)
- Collapsible account balance details with compact Budget-tab typography
- Credit-card account details with limit, available credit, current billing cycle
  (including its date range), cycle spending, and calculated payment due date using
  either a fixed due day or a legacy days-after-statement offset
- Credit card statement history: a "Statement history" link on the Billing cycle card
  opens the last 3 closed billing-cycle statements with their due amounts, each opening
  to its own transaction list, ported 1:1 from Actuali's `CreditCardCycle`; a per-account
  "Show credit card section" toggle in the account dropdown menu hides the billing
  cycle/statement history section entirely
- Loan accounts (off-budget): terms synced in Actual's `preferences` table under
  `actuali:loan:<accountId>` with Actuali's JSON fields (original balance, APR, minimum
  payment, escrow/fees, paired category, snoozed month); Actua additionally writes the
  optional `termMonths`, `paymentDay`, `startDate`, `paymentFrequency` (`monthly`,
  `semi_monthly`, `biweekly`, `weekly`) and `secondPaymentDay` keys, which Actuali ignores.
  Loans screen, loan card with payoff progress/next payment/projected payoff/total paid, and a
  payoff simulator with burndown chart are ported from Actuali's `LoanConfig`,
  `LoanAmortization` and `LoanPayoffPlannerView` (periodic interest rate rounded to the
  cent; escrow covered before principal). "Record payment" writes the interest/escrow
  charge rows and the funding-account transfer (carrying the paired category on its
  on-budget leg) as one atomic insert. The simulator's extra payment on every payment,
  one-time lump sum in a chosen month and alternative APR are Actua additions: read-only
  projections that are never saved or synced.
  The paired category's monthly target is read from the automations dry run (no new writer);
  a per-month snooze (`targetSnoozedMonth`) makes the budget template preview skip that
  category for the month, as in Actuali
- Statement-due tracking is ported from Actuali. In the **Bills calendar**, a cycle can
  supply a date without supplying a payable amount. Only a statement for that due date
  supplies the amount/status; no matching statement means unknown, not zero or paid.
  Neither the live card balance nor a different month's statement is a fallback. A
  confirmed zero due is distinct from payment of a positive statement. The calendar
  does not initiate bank payments. Other card views may still present the running balance
  as a separately labeled account figure.
- Opt-in Android credit-card payment reminders at 7, 5, 3, and 1 days before
  due for an unpaid statement, with permission handling, stale-work cancellation,
  delivery-time statement validation, and unpaid-first stable due-date sorting
- Opt-in, device-local scheduled-transaction reminders for the open budget, at 9 AM on the
  due date and optionally 1, 3 or 7 days before it. A reminder targets a schedule's
  persisted `next_date` occurrence while it is neither completed nor paid, so posting,
  skipping, matching a transaction (early payments included), editing or deleting it
  replans or withdraws the reminder after the next local write or sync; each reminder is
  re-validated against the budget when it fires. WorkManager keeps planned reminders across
  process death, reboots and updates. Hidden balances omit the amount, and the secure lock
  screen shows a generic public version. Tapping opens the schedule, or the schedule list
  when it no longer exists. Missed (overdue) occurrences are not re-notified.
- Database-backed complete-history transaction search, including live split-child
  payees, notes, imported descriptions and categories; stable database paging
- Character-by-character payee-picker filtering with one alphabetical result list
  across ordinary payees and matching transfer accounts
- Payee-picker "Suggested" group like Actual's Suggested Payees: favorite payees, then the most-used
  payees of the last 12 weeks, up to five in total
- Per-account "Hide reconciled transactions" backed by Actual's synced
  `hide-reconciled-<accountId>` preference, so the setting is shared with the PWA;
  a selected status chip supersedes it
- Add/edit split transaction UI with per-line category, amount, direction, payee,
  notes, remaining allocation, and Actual-compatible child-row persistence, where a payee-less
  line stays payee-less until the parent itself changes
- Account, transfer-account and category pickers that save by id, with disambiguated labels when
  account names or category names (across groups) repeat
- Off-budget transaction category enforcement for standard and split create/edit
  flows, including clearing stale categories when an account changes
- Regression coverage for interrupted sync retries, transfer-pair symmetry,
  standard/split conversion, off-budget splits, rule JSON round trips, and
  credit-card due-date boundaries
- Synced Actual dashboard pages and ordered widget rows, Actuali-compatible
  widget time frames and shared rule conditions, and native Summary, Net Worth,
  Cash Flow, Spending, Markdown, Age of Money, Formula, Custom Report, Calendar,
  Crossover, Budget Analysis, Sankey, Balance Forecast, and Monte Carlo cards
  with unknown future widget-type disclosure; budgets created in Actua, and existing Actua-created
  budgets without a dashboard after syncing, get Actual's default reports dashboard

- Native Income Breakdown for the [Actual Budget Tweaks Text widget marker](https://github.com/aelxxs/actual-budget-tweaks/blob/12ffe437b255c3419801ed510ba53fb7e0f1b56c/src/features/workflows/income-breakdown/dashboard.ts).
  Its Sankey shows payee income, net-positive expense categories, spending by group and
  category, and net gain or loss. Month presets follow the device-local month start rule.
  The synced Text widget remains compatible with the browser extension, whose options live
  in browser storage. See [report parity](docs/REPORTS_PARITY.md#income-breakdown-actual-budget-tweaks).

- Opt-in foreground-only location-aware payees: automatic picker lookup after permission using
  a recent valid cached fix or concurrent enabled Android providers; distance-labelled 500-metre
  ranking; inline closest-payee selection and per-payee Save actions; eligible new-transaction
  recording; Actual-compatible CRDT storage; schema-gated writes; and synchronized picker plus
  management deletion

## Remaining version 1 work

- Remaining advanced whole-budget template evaluation beyond the shipped UI-managed targets,
  notes-managed templates, and cleanup source/sink groups;
  see [the audited behavior and staged boundary](docs/BUDGET_AUTOMATION_PARITY.md)

## Post-v1 portable features

- Broader goal-template authoring beyond the category targets, target-aware Auto Assign, and
  cleanup source/sink groups already shipped
- Bank-feed pending-import approval
- Broader country/bank parser templates beyond configurable financial-message keywords
- General Android transaction notifications and new-transaction detection beyond
  the credit-card payment and scheduled-transaction reminders already shipped
- Broader place metadata or background geofencing beyond the shipped foreground-only,
  opt-in 500-metre payee suggestions and synchronized location management

## Permanently excluded or replaced

- FinanceKit / Apple Wallet: excluded
- App Intents / Shortcuts: excluded; Android launcher actions provide the
  platform-native quick-entry/search equivalent where appropriate
- iCloud/Keychain/background-task APIs: replaced with Android storage, Keystore,
  and WorkManager equivalents

## Actua-only features (not in Actual)

**0.9.0 daily-use views.** The action center reads today's active budget and links to existing screens; a missing source is not an empty source. The weekly plan is derived from the conservative monthly forecast in integer cents. Its next-income horizon changes the end date, not the cash available. The dated purchase simulator is temporary UI state: it does not run the transaction writer, change a limit, or create a schedule.

For bank review the selected ledger account, not its displayed bank name, identifies the eligible comparison. The panel needs usable dated evidence for its targeted route; the general calendar remains separate. Explicit links are budget-scoped forecast preferences written through the existing synchronized writer. Confirm and Undo check the displayed candidates or prior link against current state. No new bank API, automatic merging of ledger rows, claim of bank-confirmed settlement, or change to the Actual wire protocol is implied.

Monthly close is a read-only report, not a synchronized “closed” flag. It distinguishes posted and pending movements, actual reserve flows from ordinary transfers, and known zero from a missing source. A current stock of linked reserves or tracked debt is not a historical balance. Opening the next budget is relative to the month under review; the separately labelled bills-calendar action is for the present. Essential is a local Home display preference and does not change the budget type, ledger, or Complete layout.

- **Groschen daily forecast** projects spendable account balances through the end
  of the local calendar month. Future income appears only in the second projection.
  Schedule occurrences, unpaid bills and installments are read from the budget and
  bank panels. The margin, explicit statement links (including a decision to keep a
  row unlinked), corrected dates and dismissals use synced `groschen-forecast-*`
  preferences scoped to the budget. Inferred matches are recomputed locally.
  Forecasts create no ledger rows and change neither schedules nor the Actual schema.
  In 0.7.0 an exact amount within the three-day window suggests a match, not a payment.
  A single such suggestion reserves the expense while it awaits review; multiple plausible
  matches can suspend the allowance. A confirmed link or Actual's schedule link can settle
  one commitment; unlinking keeps the statement row. For imported bills, the forecast uses
  bill-specific settlement evidence (or a confirmed allocation), not unrelated card credits
  or the overall card balance to mark a statement paid. In 0.8.0, an unknown due date is
  not assigned a visible calendar day. An unknown scheduled amount prevents an allowance
  estimate. The agenda filters do not alter reservations.
  The UI withholds the daily allowance and projected balances when unresolved inputs
  could change them; this is not an implicit zero or an edit to the ledger.

- **AI statement import** ([#2084](https://github.com/azimul-kabir/actua/issues/2084))
  reads PNG and JPEG images and PDFs the on-device importer cannot read. After consent,
  the configured provider receives page images or on-device OCR text. Actua validates
  returned rows and feeds them to the standard import review and writer. Saving uses the
  existing account selection, duplicate matching, rules, and CRDT write path.

- **AI category suggestions** ([#2047](https://github.com/azimul-kabir/actua/issues/2047))
  use the configured provider after consent to suggest visible categories for selected
  uncategorized transactions. Approved suggestions write category cells through the
  regular transaction writer after checking that the rows are still eligible.

- **AI transaction filters** ([#2053](https://github.com/azimul-kabir/actua/issues/2053))
  turn a typed request into Transactions filter conditions using the configured provider
  after consent. Actua validates the response, resolves category and account names to
  local rows, and applies the reviewed conditions to the on-device filter. Nothing is
  written to the budget; saved filters stay device-local.

- **AI report drafts** ([#2105](https://github.com/azimul-kabir/actua/issues/2105))
  turn a typed description into a draft custom report using the configured provider after
  consent. Actua limits the response to the report builder's options, resolves category,
  group and account names to local rows, and opens the draft in the builder; saving goes
  through the regular `custom_reports` writer, so the report matches what Actual stores.

- **AI rule drafts** ([#2054](https://github.com/azimul-kabir/actua/issues/2054))
  propose a payee-matching rule and category for selected transactions using the
  configured provider after consent. Only the selected payees' names and the category and
  category group names are sent. Actua resolves the provider's references to local payee and category ids and
  opens the standard rule editor prefilled; the rule is saved only through the existing
  rule flow, so nothing is written to the budget until the user saves it.

- **AI payee cleanup** ([#2048](https://github.com/azimul-kabir/actua/issues/2048))
  suggests which selected payees in Manage Payees are the same merchant and a clean name
  for each group, after consent. Only the selected payees' names are sent; transaction
  counts, rules and the other payees stay local and are used only to resolve and preview
  each proposal. Each proposal is applied, edited or dismissed on its own through the
  existing payee merge (undoable) and rename, so nothing is written until the user
  applies it. Transfer payees are never included.

- **AI spending explanations** ([#2049](https://github.com/azimul-kabir/actua/issues/2049))
  can highlight category changes when a Spending card compares two actual periods. The
  provider selects references from Actua-calculated aggregates after consent. Actua
  renders the amounts and opens contributing transactions locally.

- **AI transaction drafting** ([#2050](https://github.com/azimul-kabir/actua/issues/2050))
  uses the configured receipt AI provider to extract fields from a user-entered description.
  Account, category and payee hints are matched locally against the editable form's choices.
  Exact matches take priority over normalized and whole-word matches. Tied hints leave their
  fields unchanged. Known payees use the existing rule preview. A draft keeps its resolved explicit
  fields and may suggest the payee's most-used visible category from the past 180 days when the
  preview leaves the category empty. The form uses the existing transaction save and sync behavior.

- **Optional AI receipt scanning** ([#1862](https://github.com/azimul-kabir/actua/issues/1862))
  can read a captured, picked or shared receipt with OpenAI, Claude, Gemini, OpenRouter or a configured
  OpenAI-compatible endpoint. On-device OCR is the default and the fallback. Each upload
  requires confirmation and sends only the selected receipt image or its OCR text. API keys
  stay encrypted on the device outside sync and backups. Suggestions prefill the editable
  transaction form without changing the Actual protocol, database or save path.

- **Category and account emoji icons** are device-local preferences scoped to the local budget,
  entity kind, and entity ID. Actual has no icon field for either entity. Icons are excluded from budget backups and exports,
  just like favorites, and do not enter the budget database or CRDT messages. Lucide icons (a Supporter
  extra) use the same field as `lucide:<name>` keys and are drawn from a curated subset bundled in the app.

- **Payment account mappings** for shared payment screenshots ([#1861](https://github.com/azimul-kabir/actua/issues/1861))
  are device-local preferences scoped to the local budget ID: words from a screenshot's payer and payment
  method rows and the account they suggest. They never enter the budget database, CRDT messages,
  backups or exports, and are excluded from Android backup and device transfer. A suggested account is
  only a form value; nothing is saved until the user taps Save, and no account is created.

- **Transaction deletion undo** ([#1355](https://github.com/azimul-kabir/actua/issues/1355))
  is a single session-scoped action. It restores the original cells, including split and transfer
  changes, in a new atomic CRDT batch. If another write to an affected transaction row has entered
  the local log since deletion, the entire undo is refused. Receipt files stay available during
  the undo window. Undo history stays in memory and expires when the snackbar closes or the budget
  session ends.

- **Payee and category undo** ([#1356](https://github.com/azimul-kabir/actua/issues/1356))
  shares the transaction undo window. Restoring mappings recovers the original transaction and rule
  references. Category transfers restore previous destination budget amounts and zero new destination
  amounts, as [Actual's undo does](https://github.com/actualbudget/actual/blob/59fe126f637d858c061e1eeedbef5436c8f2225a/packages/loot-core/src/server/undo.ts#L161-L203).
  The guard also watches related entities, such as the surviving payee in a merge.

- **Receipt photos** (scanning in every build: Google Play and the GitHub APK): kept photos live outside
  `db.sqlite` under `files/ReceiptPhotos/<budget id>/<transaction id>.jpg`, or in the optional
  user-selected `Actua receipts/<budget id>/<transaction id>.jpg` folder. Actual has no attachment
  field: no photo enters Actual sync, the message log, standard exports, local or Google Drive
  backups, Android backup or device transfer. WebDAV backups extend the ZIP with
  `ReceiptPhotos/<transaction id>.jpg` entries inside ACTUABKP authenticated encryption, including
  private photos and the currently accessible chosen folder. Receipts have no fixed total-size cap;
  streaming storage checks retain 32 MB of device working space. The standard budget-data import cap
  remains unchanged. Restore validates entry sizes/checksums and stages photos,
  recovers them into private storage under the destination budget id, and preserves existing photos
  absent from the backup. Private copies take precedence over external copies; external folders
  are never overwritten by restore. Older WebDAV backups without photos still restore. Photos from
  unselected or inaccessible folders cannot be backed up. Removing a transaction or budget deletes
  its photos; remote deletions may leave unreferenced local photos. This is an Actua-only extension,
  with no upstream protocol/database change.
- **Running total for a category list** (Transactions filtered to one category, with the Running balance
  option on): each row shows the running total of the rows listed, oldest to newest, in exact integer
  cents. Actual's register shows running balances for accounts only, so this is not Actual behavior. It
  is the total of exactly the rows shown (any account, month, search or hidden-reconciled filter narrows
  it), not the category's budget balance, which includes rollover and the budgeted amount. A split adds
  only its lines in that category, and a split with a line in the category now appears in the category's
  list. Transfers without a category and upcoming schedule rows are not counted.

## Port maintenance

When upstream Actuali changes, compare the relevant Swift model, service, test,
and view behavior before changing Android. Port financial and synchronization
semantics with tests; adapt only platform presentation and lifecycle behavior.
Record deliberate exclusions here so the Android project never presents an
Apple-only feature as unfinished work.

