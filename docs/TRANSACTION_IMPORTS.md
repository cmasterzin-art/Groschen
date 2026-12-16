# Transaction imports

Actua imports bank data through reviewable transaction candidates. Parsing never writes directly to
the budget. Only rows selected on the review screen are committed, together, through the normal
Actual-compatible CRDT transaction writer.

How bank sync and file import compare with Actual Budget, row by row, is tracked in
[BANK_SYNC_PARITY.md](BANK_SYNC_PARITY.md).

## CSV statements

The file picker accepts local CSV or plain-text files. Processing stays on the device. Actua detects
comma, semicolon, and tab delimiters and suggests roles for common headers. Before importing, users
can map each column to Date, Payee, Notes, Reference, Amount, Debit, Credit, or Ignore; choose a date
format; and indicate whether a single amount column lists expenses as positive numbers. Separate
debit and credit columns always retain their normal debit-negative, credit-positive meaning.

Statements can also be shared to Actua from a banking app, mail client or file manager (share, or
"Open with"). Actua accepts CSV, XLSX, PDF, OFX, QFX, QIF and CAMT.053 files,
chosen from the file extension and then the MIME type, and opens the usual import review with the
file loaded. Nothing is imported until the review is confirmed. Shared files are read through the
temporary `content://` grant from the sending app; a file of any other type is rejected with a message
instead of being guessed as CSV. Only one file is handled per share, and pasted or shared text keeps
its existing message flow. See [Read with AI](#read-with-ai) for shared PNG and JPEG images.

Mappings can be saved as named device-local profiles. A profile is loaded only when the user chooses
it and the statement has the same number of columns. Profiles do not contain statement rows or budget
data.

## Review, duplicates, and history

Malformed rows are excluded and reported. Candidate rows remain editable. A row whose normalized
date, amount, and payee repeat an earlier row in the same file starts unchecked and is labelled
"Repeated in this file"; a user may deliberately select it, because some banks legitimately repeat
equal purchases.

As in Actual, a row with the same amount as an existing transaction in the selected account dated
within seven days (a matching payee is preferred) is shown with that match, and importing updates
the existing transaction instead of adding a copy. Tick **Add as a new transaction** to import it
separately; a match that is reconciled is left unchanged. Payee names from statement files are
title-cased, as in Actual; captured notifications, shared text and Tasker rows keep the case they
arrived in, as bank sync does. **Mark as cleared** (on by default) sets whether imported rows arrive
cleared. The choice is remembered per budget, shared by the import and Review captured screens,
and followed by **Import** on a capture notification ([#1529](https://github.com/azimul-kabir/actua/issues/1529)).

Captured notifications and automation broadcasts can belong to different accounts, so each queued
row has its own **Account**, pre-filled when its account hint names one (an exact account name, or
digits that appear in exactly one account's name). Every ticked row that has an account is imported
together in one batch, each matched against its own account; ticked rows without an account stay
queued until one is chosen. When no hint names an account, a row starts with the account last imported for
the same hint (such as the card's last digits) or, without a hint, the same source app, and
otherwise with the **Default account** (set under Bank notifications or at the top of Review
captured). **Account for all** at the top of the review fills every row still without an account.
These choices are kept on the device per budget and cleared with the notification data. Automation rows
without an `account` share their `source` (default `Automation`; `Tasker` for the Tasker plugin), so send `account` or a distinct `source`
per card if one automation feeds several accounts. Statement files and pasted text import into the single **Import into**
account.

After approval, Actua stores a bounded device-local history of the latest 20 imports: source file
name, format, target account name, imported/skipped counts, and time. Raw rows, messages, balances,
and statement files are not retained. History can be cleared from the import screen.

## XLSX and PDF statements

Actua reads the first XLSX worksheet directly from the local OOXML archive, including shared and
inline strings, sparse columns, and Excel serial dates. It locates a likely header row within the
first 25 rows so common statement preambles do not need to be removed manually.

Actua extracts text-based PDFs on your device when it recognizes a transaction table. File imports
are limited to 25 MB, and expanded XLSX worksheet parts have a separate size limit.

### Read with AI

When the on-device importer cannot read a PDF, or when you pick a PNG or JPEG statement,
**Read with AI** is available if you configured a provider in Manage → AI assistant.
For images shared from another app, choose **Import as statement** from Actua's image prompt.
Check the page or image count, the provider and endpoint, what will be sent, and the estimate
when available, then confirm to send. **Send OCR text only** sends the text recognized on
your device. Image mode sends compressed images. Actua reads up to 12 pages, one per request,
and shows progress with a Cancel action. Check dates, amounts and descriptions in the
standard import review before you confirm.

## OFX, QFX, QIF, and CAMT.053 XML statements

Actua supports standard financial statement exchange formats matching Actual Budget:

- **OFX and QFX:** Open Financial Exchange (OFX) and Quicken (QFX) SGML/XML statement files. Actua extracts transaction dates, amounts (a lone comma is read as the decimal mark, as in Actual from its next release, so `-19,78` is -19.78), payees, notes, and the unique `FITID` (Financial Institution Transaction ID) stored as `financial_id`.
- **QIF:** Quicken Interchange Format (QIF) files. Actua parses standard bank, credit card, and cash transactions with standard date formats, amount fields, payees, and memo fields. Quicken's duplicate amount code `U` and other unrecognised detail codes are ignored, and `T` stays the amount.
- **CAMT.053:** ISO 20022 XML bank-to-customer statement files. Actua processes debit/credit entries, booking dates, remittance information, counterparty names, and entry references.

These formats are parsed entirely on your device. For formats with stable transaction IDs (`FITID` in OFX/QFX and entry references in CAMT.053), Actua enforces exact-ID deduplication against previously imported rows so duplicate statements do not re-import existing transactions.

## SMS, email, and app notifications

SMS or email transaction alerts can be pasted into the import screen or shared to Actua through
Android's text share sheet. Actua requests neither SMS access nor mailbox access. The parser requires
explicit debit/credit wording and a labeled or currency-prefixed amount, then extracts the date,
payee, reference, and account/card suffix when available. The payee is the merchant for money out
(the first "at"/"to") and the sender for money in (the first "from"), skipping phrases that name a
wallet, balance, card or account. Every result remains review-only.

Users may optionally enable Android notification-listener access for future transaction alerts.
This is a system-level sensitive permission and is never enabled silently. Actua ignores messages
from apps the user has not explicitly selected, ignores messages that do not match the financial
parser, and stores at most 100 normalized candidates. An empty allowed-app list captures nothing. Raw notification
text is not retained. While captured transactions wait, the Accounts tab shows an inbox icon with their
count; it opens **Review captured**, a page with only the waiting rows. The Accounts tab icon in the
bottom bar shows the same count from any tab, and long-pressing the launcher icon offers a
**Review captured** shortcut. Android 15 hides alert text
that looks like a one-time code from notification listeners, so such alerts cannot be captured. With **Notify about captures** on (off by default; Android 13+
asks for notification permission), each queued transaction also posts a notification showing its
payee and amount, hidden on the lock screen unless the system allows private content. **Review**
opens **Review captured**. **Import** appears only when the transaction already has an account (from its hint,
the account last chosen for the same card or app, or the default account) and imports just that row through the same
path as the review screen. Tapping the success notification opens the **All accounts** register. If the import
fails, the row stays queued and the notification opens **Review captured**. Captured data, parser settings, and capture state can be deleted together.

Debit and credit keyword sets are configurable for different bank wording. Keywords match whole words, and wording that only names the card ("credit card", or the source app's own "<App> Credit" product) is ignored, so a purchase alert from a credit card isn't read as money in. Confidence is high when
both a payee and reference are found, medium when a payee is found, and low when the source must be
used as the payee. For captured notifications the source is the app's name, such as "Chase", not its package. An unambiguous card/account suffix can select an Actual account whose name contains
the same digits. Category assignment is not guessed from merchant text; Actual rules run on every
imported row, as they do in Actual's import, and can categorize or rename it.

By default, notes read "Imported from <source>", and a row whose message names no merchant uses the
source as its payee. Under Bank notifications, **Leave payee empty when unknown** leaves that payee
empty instead (a recognized merchant is still used), and **Leave notes empty** drops the notes. Both
are off by default and apply to captured notifications, shared or pasted alert text, and automation
broadcasts, including the Tasker plugin; `payee` and `notes` sent by an automation app always win.
**Note text for imports** (shown while notes are on) replaces "Imported from <source>" with your own
text, up to 100 characters; `{app}` is replaced by the source name, so two people sharing a budget can
each use "Sam: {app}". It is saved on this device only, not synced, and left empty it keeps the default.
Rows already waiting in review keep their values. A row with no payee imports without one, as in
Actual. Statement files are not affected.

### Custom capture patterns

In **Import transactions → Capture patterns**, add a pattern for any source or one of the apps
allowed under **Notification apps**. Rules are tested in the displayed order. A match must
produce a usable amount, direction, and date if the pattern captures one. The built-in
parser handles alerts that match no usable rule.

Use a named group for the amount, such as `(?<amount>[\d.,]+)`. Optional groups are
`payee`, `date`, `account`, `reference`, and `direction`. Fix the rule to Expense or Income,
or let Actua match the debit and credit keywords. Turn on **Match keywords inside words**
for languages that do not put spaces between words. Set the number separators to match
the alert. Leave the date format blank for ISO dates, or use a format such as
`MMM d` for a month and day. With no year, Actua uses the most recent matching
date on or before today. Patterns use RE2 syntax. Use `(?s)` when a dot should also
match line breaks in expanded notifications.

Paste a fictional or redacted alert into the message box, select its **Test source**,
and tap **Test capture patterns** to preview the rule and extracted fields. Export rules to
a JSON file to share them. Import appends new rules after the existing rules and skips
exact duplicates. These files contain rule definitions only.

An automation using the `text` extra can use global rules, or pass the app package ID
in its existing `source` extra to select an app-specific rule.

## Tasker and other automation apps

Automation apps such as Tasker, MacroDroid, or Automate can do their own notification parsing and
hand Actua the result. This helps with apps that post alerts for many cards in changing formats,
such as Google Pay. The integration is off by default. Turning on **Accept transactions from automation
apps** on the import screen creates a random per-install token, which can be copied or replaced there.

### Tasker plugin (recommended)

In a Tasker task, add *Plugin → Actua → Queue transaction*. The form has a field for every value
below, and each field accepts Tasker variables such as `%amount`. The token is filled
in for you, and the form offers to turn the integration on if it is off. **Account** has a list of
the open accounts whose names select them on review; typing a name, digits or a variable still works. The amount is
the first number in the field, so currency symbols and other text such as `Rs.10.69` or `10.69 USD`
are ignored. Minus signs before it are counted, so `-%amount` turns a charge of `10.69` into an
outflow and a refund of `-10.69` into money in. **Type** Debit or Credit always wins over the sign:
use Debit with plain `%amount` when every alert is a charge, or keep **From the amount's sign**
with `-%amount` when the app shows refunds with a minus. A variable that is still unset when the action runs (a literal
`%payee`) counts as empty, and an unset amount variable is named in the reason. Tasker waits for the result: if Actua ignores the transaction, the action
fails and `%errmsg` holds the same reason the import screen shows. Replacing the token in Actua stops
saved actions until each is opened and saved again.

### Broadcast intent

Other automation apps, or Tasker without the plugin, send a broadcast (Tasker: *Send Intent*,
Target *Broadcast Receiver*) with:

- Action: `com.azimulkabir.actua.action.QUEUE_TRANSACTION`
- Package: `com.azimulkabir.actua`
- Extras (Tasker's `key:value` form):

| Extra | Required | Meaning |
|---|---|---|
| `token` | yes | The token shown on the import screen |
| `amount` | yes, unless `text` is sent | Decimal amount with at most two decimals, e.g. `-12.34`. Negative is an outflow. Thousands commas are ignored. |
| `type` | no | `debit` or `credit`; overrides the sign of `amount` |
| `payee` | no | Defaults to the source label, or empty with **Leave payee empty when unknown** |
| `date` | no | `YYYY-MM-DD`; defaults to today |
| `notes` | no | Transaction notes; defaults to the **Note text for imports** setting ("Imported from <source>" by default), or empty with **Leave notes empty** |
| `reference` | no | Bank reference or transaction ID |
| `account` | no | Account to select on review: an exact account name (case-insensitive), or digits such as the last card digits that appear in exactly one account's name |
| `source` | no | Label shown during review; defaults to `Automation` (`Tasker` for the Tasker plugin) |
| `text` | no | Raw alert text to run through Actua's own message parser instead of `amount` |

Example Tasker extras: `token:%ACTUA_TOKEN`, `amount:-%amount`, `payee:%merchant`,
`source:Tasker: GPay`.

### Step by step with Tasker's Send Intent

1. In Actua, open **Import transactions**, turn on **Accept transactions from automation apps**, and tap
   **Token** to copy it. In Tasker, store it in a global variable such as `%ACTUA_TOKEN`.
2. Create a profile that fires on the bank app's notification (*Event → UI → Notification*, or an
   AutoNotification intercept) and set variables for the amount and payee from its title and text.
   Remove currency symbols from the amount: `$25.00` is rejected, `1,234.56` is accepted.
3. Add the task action *System → Send Intent* and fill in:

   | Field | Value |
   |---|---|
   | Action | `com.azimulkabir.actua.action.QUEUE_TRANSACTION` |
   | Cat | None |
   | Mime Type, Data | empty |
   | Extra | `token:%ACTUA_TOKEN` |
   | Extra | `amount:-%amount` |
   | Extra | `payee:%payee` |
   | Package | `com.azimulkabir.actua` |
   | Class | empty |
   | Target | **Broadcast Receiver** |

4. Run the task, then tap the inbox icon on the Accounts tab (or **Review captured** on the import screen).

Each Extra must start with its key and a colon. `%amount` on its own sends no `amount` extra, and a
broadcast without `token:` is ignored. When a broadcast is ignored, the import screen shows
**Last broadcast ignored** with the reason, such as a missing or wrong token or an invalid amount.
The reason and time are kept, never the values sent; it clears after the next accepted broadcast,
a new token, turning the integration off, or deleting notification data.

- **Credit cards:** send `type:debit` with `amount:%amount` so a charge shown as `25.00` is an
  outflow whatever sign the notification uses. A hand-typed `amount:-%amount` also works, but turns
  an already negative amount into `--25.00`. If `%amount` wasn't set when the action ran, **Last
  broadcast ignored** names the variable.
- **Two accounts in one app:** create one profile per notification title, each with its own Send
  Intent, and send `account:` with the exact Actual account name, e.g. `account:Amex Gold`. Both
  accounts' rows can then be imported together.
- **Fewer Extra fields:** if your Tasker version shows only three Extra fields, use them for
  `token`, `amount` and `payee`, or send the broadcast from a *Java Code* action instead.

### Sending every extra with Tasker's Java Code action

Tasker's *Code → Java Code* action can send all extras in one step, without the Extra field limit.
Set local variables such as `%amount`, `%payee` or `%account` earlier in the task; unset or empty
ones are skipped. The token is read from the global `%ACTUA_TOKEN`.

```java
import android.content.Intent;

intent = new Intent("com.azimulkabir.actua.action.QUEUE_TRANSACTION");
intent.setPackage("com.azimulkabir.actua");
intent.putExtra("token", tasker.getVariable("ACTUA_TOKEN"));

/* Tasker variable names without the % prefix. */
String[] keys = { "amount", "type", "payee", "date", "notes", "reference", "account", "source", "text" };
for (int i = 0; i < keys.length; i++) {
    String value = tasker.getVariable(keys[i]);
    /* Keep digits, minus, comma and point, so "$ -12.34" is sent as "-12.34". */
    if (value != null && keys[i].equals("amount")) value = value.replaceAll("[^0-9.,-]", "");
    if (value != null && value.length() > 0) intent.putExtra(keys[i], value);
}
context.sendBroadcast(intent);
```

The cleanup keeps commas as thousands separators, so amounts must use a point for decimals.

### Step by step with MacroDroid

MacroDroid needs no root and no plugin. The simplest setup sends the whole alert as `text` and lets
Actua's own message parser read the amount, as it does for captured notifications. This also helps
on phones where Actua's notification capture misses alerts but MacroDroid's trigger sees them.

1. In Actua, open **Import transactions**, turn on **Accept transactions from automation apps**, and tap
   **Token** to copy it.
2. In MacroDroid, create a macro with the trigger *Notification → Notification Received*. Pick the
   bank or messages app, and set the text filter to a word every alert from that card contains, such
   as the card's name, so unrelated notifications aren't sent.
3. Add the action *Applications → Send Intent* and fill in:

   | Field | Value |
   |---|---|
   | Target | **Broadcast** |
   | Action | `com.azimulkabir.actua.action.QUEUE_TRANSACTION` |
   | Package | `com.azimulkabir.actua` |
   | Class, Data, MIME type | empty |
   | Extra 1 | name `token`, value the copied token |
   | Extra 2 | name `text`, value the notification text, inserted with the magic text button |
   | Extra 3 (optional) | name `account`, value the exact Actual account name |

4. Test the action first: temporarily set Extra 2 to a fixed alert such as `compra de MXN$12.34`, run
   the macro manually, and check **Review captured** for a −12.34 row, then reject it.

Notes:

- **Only two extras:** send `token` and `text`. Choose the account once during review; later rows
  from the same source start with that account.
- **Several cards or banks:** use one macro per card, each with its own text filter and `account`,
  or a distinct `source` extra so rows are labeled by card instead of `Automation`.
- **Parsing in MacroDroid instead:** if Actua's parser doesn't recognize an alert's wording, extract
  the amount into a MacroDroid variable and send `amount` (and optionally `payee`) instead of
  `text`, as in the broadcast table above.
- Treat the macro export as containing the token: remove it before sharing a `.macro` file.

Accepted broadcasts join the same bounded review queue as captured notifications and are reviewed
and imported the same way. Nothing is written to the budget until the user imports it. Broadcasts
are ignored when the integration is off, the token is missing or wrong, or the fields are invalid,
and the import screen names the reason.
Turning the integration off, replacing the token, or deleting notification data stops old senders.
