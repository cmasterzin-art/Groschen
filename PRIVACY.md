# Privacy Policy

_Last updated: 2026-12-13_

Actua is an independent, community-built Android client for [Actual
Budget](https://actualbudget.org/). It is not affiliated with or endorsed by
the Actual Budget team. This policy explains what data Actua handles and
where it goes.

## Your budget data

Actua connects directly to the Actual server **you** configure — your own
self-hosted instance. Budget data (accounts, transactions, categories,
budgets, rules, schedules and reports) is synchronized between that server
and your device using Actual's end-to-end encrypted sync protocol, and a copy
is kept in a local, on-device SQLite database so the app works offline.

Actua does not operate a server of its own, and your budget data is never
sent to the developer or to any third party controlled by this project. Your
budget syncs only with the Actual server you provide. Budget data goes anywhere
else only if you set up or choose it: the [optional AI
features](#optional-ai-features) send selected details to your AI provider, and
Google Drive and WebDAV backups send encrypted copies to your own storage.

## Credentials and encryption keys

Server credentials and sync/encryption keys are stored using the Android
Keystore and are not readable by other apps. They are never logged or
transmitted anywhere other than to your configured Actual server as part of
authentication, sync and ending your session when you disconnect.

## Location-aware payees

Actua can optionally suggest payees based on your location while the app is
open. This feature is off by default, requires you to explicitly grant
foreground location permission, and does not run in the background. When
enabled, any saved payee coordinates are stored as part of your budget data
(local SQLite database and your Actual server, subject to the same sync
described above) — not with any separate location or advertising service.
You can inspect or delete saved payee locations at any time from Settings →
Privacy → Payee Locations, or turn the feature off to stop recording new
locations.

## Imports

Actua processes CSV, OFX, QFX, QIF, CAMT.053, XLSX, PDF, SMS and
notification imports on your device. Imported transactions sync to your own
Actual server like other budget data. Actua reads shared attachments using the
temporary access Android grants and does not keep the originals. For PNG or JPEG
images and PDFs Actua cannot read on the device, you can choose the optional AI
fallback described below.

## Exports

Actua can export transactions to a CSV file. The file is written only to the
location you choose in Android's file picker and is not uploaded anywhere. It
is an ordinary, unencrypted file that contains your transaction details, so
keep it as private as the budget itself.

## Bank notifications and automation apps

Capturing bank notifications is off by default. It works only after you turn
it on, choose which apps to read, and grant Actua notification access in
Android's settings. Actua then reads the title and text of new notifications
from those apps only, on your device. It keeps just the transaction details it
recognizes (date, amount, payee, reference, a card or account suffix, the
source app's name) in a review queue on your device; it does not store the
notification itself and ignores notifications from every other app.

Transactions sent by Tasker or other automation apps are accepted only while
you have turned that option on, only with the private token Actua shows you,
and they join the same queue. Nothing in the queue is written to your budget
until you approve it.

To pre-fill accounts, Actua remembers on your device the account you chose
for each card or source and an optional default account, per budget. Deleting
notification data on the import screen removes the queue, those choices, the
parser settings and the token.

When you enter a foreign-currency amount, Actua remembers on your device the
last exchange rate you typed for each currency, the last currency used and
whether foreign entry is on, so it can fill them in next time. Rates are typed by you; Actua never fetches them
from the network, and they are not synced.

## App lock and screen privacy

Actua can optionally ask you to unlock it with a fingerprint, face or your
device PIN, pattern or password. The check is done by Android's own biometric
prompt: Actua only learns whether it succeeded and never receives, stores or
transmits your biometric data or device credential. For this Actua declares
Android's `USE_BIOMETRIC` (and `USE_FINGERPRINT` on older versions)
permissions, which are normal permissions that show no prompt. The setting and
its timeout, and an optional "Hide widget amounts" choice (which hides amounts on
home-screen widgets while the lock is on) are stored on your device only. The
lock also applies when Actua is opened from a widget, a notification, the share
sheet or the Tasker setup screen. A separate setting hides Actua's
screens from the recents list and blocks screenshots and screen recording.

## Notifications

Actua can post notifications only when you turn them on: credit-card payment
reminders, scheduled-transaction reminders, and a notification for each
captured transaction. They are created on your device from your budget data
and never sent through a notification service. Scheduled-transaction
reminders and capture notifications hide their details on a secure lock
screen.

While you finish an OpenID sign-in in your browser, Actua shows a short-lived
"Waiting for sign-in" notification. It keeps Actua running so it can receive
the sign-in result from your server, contains no account or budget details,
and disappears when sign-in finishes or after a few minutes. For this Actua
declares Android's `FOREGROUND_SERVICE` permission, a normal permission that
shows no prompt.

## Local network access

On Android 17 and later, Actua asks for Nearby devices (local network) access
when you connect to an Actual server, WebDAV server, or OpenAI-compatible AI
endpoint on your local network.

## No analytics, ads or tracking

Actua does not include analytics, crash reporting, advertising or other third-party
tracking SDKs, and does not collect usage data about you.

The one exception is receipt scanning in the Google Play version and in the GitHub
Release APK (`Actua-v<version>.apk`). It uses Google ML Kit, which can send technical
diagnostics to Google (see Receipt scanning below). Actua itself still shows no ads,
collects no usage data and sends no analytics of its own.

## Diagnostics

Actua keeps a short log of recent app activity on your device (Settings →
About → Diagnostics) to help troubleshoot problems: crashes, failed actions,
screens opened, syncs, server requests and the steps of an OpenID sign-in
(for example that the browser returned to Actua and how long it took). It
records error types, code
locations, request paths, status codes, timings and counts only. It never
records error text, your server address, passwords, tokens, encryption keys or
budget data.
Entries older than seven days are deleted, and you can clear the log at any
time. The log never leaves your device unless you copy, save or email the
report yourself.

## Settings backup

Backups → Settings backup saves this phone's Actua settings (display, home and
tab layout, notification capture patterns and keywords, import rules, app lock
choices and similar) to a file you choose. The file is encrypted on the phone
with a password you enter, using the same client-side encryption as other
backups, and Actua does not send it anywhere: you decide where to keep it. It
does not contain your budget. Backup passwords, Google Drive and WebDAV sign-in,
trusted certificates, client certificates, your AI provider settings and API key, the receipt
photo folder permission, widgets and notification access are never included. If you turn on "Include server login",
the file also holds your server sign-in token, any custom headers and the
budget encryption keys, only inside the encrypted file; anyone with the file
and its password can use them, so keep it private.

## Backups and Google Drive

Automatic local backups stay in private app storage on your device and are not
uploaded anywhere unless you configure an optional destination.

If you choose to enable Google Drive backup:
- Actua connects directly to the Google Drive API to upload encrypted backup
  archives to your personal Google Drive account.
- Actua requests least-privilege access strictly to files it creates
  (`https://www.googleapis.com/auth/drive.file`). It cannot access your other
  Google Drive files or folders.
- Backup archives are encrypted on-device before transmission using client-side
  authenticated AES-256-GCM encryption with a key derived from your backup
  password. Google cannot decrypt or view your budget contents.
- OAuth tokens and encryption keys are stored using the Android Keystore in
  private app storage and are explicitly excluded from Android cloud backups
  and device-to-device transfers.
- You can disconnect Google Drive and revoke access at any time from Settings →
  Backups.

## WebDAV backup

If you choose to set up WebDAV backup (for example with Nextcloud, ownCloud, or a
NAS):
- Actua connects directly to the WebDAV server whose address you enter. It does not
  use any server of its own, and nothing is sent to the Actua developers.
- Backup archives are encrypted on your phone before they are sent, with the same
  client-side authenticated AES-256-GCM encryption used for Google Drive backups,
  using a backup password you choose. The server only receives encrypted files and
  the file and folder names Actua creates (a folder per budget and a date-based
  file name).
- Your WebDAV username and app password, and the backup password, are stored using
  the Android Keystore in private app storage and are explicitly excluded from
  Android cloud backups and device-to-device transfers.
- Connections use HTTPS by default. Plain HTTP is only used if you turn it on
  yourself, after a warning that your username and app password could then be read
  on the network. If the server uses a self-signed certificate, you can review and
  trust that one certificate for that server; hostname checking stays on.
- You can disconnect WebDAV at any time from Settings → Backups. This makes Actua
  forget the address and passwords on your phone; it does not delete backups
  already on your server.

## Receipt scanning

Actua can read a receipt photo to suggest a payee, date and
total:
- The photo is read on your phone with Google ML Kit's text recognition, using a model
  that is bundled with the app. With the default on-device parser, Actua does not upload
  the receipt image or recognized text.
- **Google may receive technical diagnostics from ML Kit.** The ML Kit library that does
  the reading can send technical diagnostics and usage data to Google over HTTPS: for
  example the phone model and Android version, Actua's package name and version, an
  installation identifier that is not meant to identify you, and how long a scan took or
  whether it failed. Google's ML Kit documentation lists this data and says it is not
  passed on to other companies. The data Google lists is technical metadata; it does not
  list receipt photos, recognized text or budget data. Actua cannot switch this reporting
  off. We have not confirmed that ML Kit's bundled text recognition models send it,
  because Google's list does not cover them, so this describes what the library can do.
  See [Google's ML Kit data disclosure](https://developers.google.com/ml-kit/android-data-disclosure).
- A photo you take is written to the app's temporary cache only while it is read, and is
  deleted after the scan. Actua prepares a temporary compressed copy for the transaction
  form, which is removed when you leave the form unless you choose to keep it (see below).
  You can also scan a gallery photo or share a screenshot from another app using Android's
  temporary image access. Actua does not keep the recognized text.
- A payment screen's payer and payment method rows are used only to suggest the account on
  this transaction. Payment account mappings you add (Settings → Transactions → Receipt photos →
  Payment accounts) are kept only on this device, are not in backups and are never sent.
- Nothing is saved from a scan until you check the transaction and tap Save.
- The camera app (not Actua) takes the photo, so Actua does not ask for camera permission.
- Latin, Chinese, Japanese, Korean and Devanagari scripts are read. Receipts in Cyrillic,
  Arabic, Hebrew, Thai, Greek or Bangla may be read badly or not at all.
- Receipt scanning is in the Google Play version and in the GitHub Releases APK
  (`Actua-v<version>.apk`).

### Keeping a receipt photo

After a scan you can turn on "Keep the receipt photo" before saving the transaction:
- The photo is stored as a compressed copy (longest side 1600 pixels) in Actua's private
  storage on this phone, in a folder per budget, named after the transaction. You can open
  it again from the transaction and remove it there.
- Photos are never synced to an Actual server. Encrypted WebDAV backups include kept photos
  from private storage and the currently accessible receipt folder, and restore them with their
  transactions. Local backups, Export archive and Google Drive backups still exclude photos.
  The transaction link is a file name, never a synced budget field. Android backup and
  device-to-device transfer exclude private photos.
- Restoring a WebDAV backup recovers its photos into private storage, including on another
  phone. Older backups without photos and re-downloading from Actual cannot recover them.
  Restoring preserves existing photos absent from the backup; restored copies take precedence
  over copies in the selected external folder.
- Deleting the transaction deletes its photo, and removing a budget from the device
  deletes that budget's photos.
- The app lock protects the photo while it is inside Actua. Actua includes it in WebDAV backups when you configure that destination.

### Choosing a receipt photo folder

In Settings → Transactions → Receipt photos you can choose a folder for new photos, for
example on an SD card or in a folder that a sync app such as Nextcloud mirrors. This is
off by default.
- Photos in that folder are **outside Actua's control**: the app lock does not protect
  them, other apps with access to the folder can read them, and any app that syncs or backs
  up that folder will copy them. Actua includes readable photos in encrypted WebDAV backups when configured, as explained
  before the folder picker opens.
- The folder is picked with the system folder picker, so Actua can only reach that folder
  and keeps the permission only on this phone. The setting is excluded from Android backup
  and device transfer.
- Photos go to `Actua receipts/<budget>/<transaction>.jpg` inside the folder, one subfolder
  per budget. Photos already kept stay where they are, and are not moved when you change
  the folder; photos left in a folder you stop using are no longer shown in Actua.
- Deleting a transaction deletes its photo in the folder, and removing a budget deletes
  that budget's subfolder, where the folder allows it.
- If the folder is gone, unmounted or no longer allowed, new photos are kept in private
  storage instead and Actua tells you; transactions always open.
- Photos enter encrypted WebDAV backups only, never Actual sync, local or Google Drive backups, or standard exports.

## Optional AI features

Actua has no AI service of its own and includes no API key. These features stay
off until you set up a provider in Manage → AI assistant with your own API key
or your own server.

- **You start every request.** Each feature first shows where the data goes and
  asks you to confirm. Nothing is sent in the background.
- **Requests go straight from your phone to the provider you chose:** OpenAI,
  Anthropic, Google (Gemini), OpenRouter or your own OpenAI-compatible endpoint.
  They do not pass through the Actua developer.
- **The provider receives** the data listed below for that feature, your API key
  and, as with any internet connection, your IP address. How it stores and uses
  that data, including whether it trains on it, is set by your agreement with
  the provider, so read its privacy policy. It may also charge you. OpenRouter
  forwards your request to the model provider you choose, whose data handling
  and charges apply as well as OpenRouter's.
- **A custom endpoint over plain HTTP** receives your data and key without
  transport encryption.
- **Actua stores the settings and API key** on your device with Android Keystore
  encryption and leaves them out of backups and diagnostics. **Test connection**
  sends only a sample prompt. You can turn AI off or remove the configuration in
  Manage → AI assistant.

### Optional AI receipt scanning

AI receipt scanning starts off. If you enable it, Actua asks before each upload and
sends either a compressed receipt image or the OCR text, according to your settings,
directly to the selected provider. Both may contain personal or payment information.
If you decline or the provider cannot read the receipt, Actua uses on-device scanning.

Actua does not include your budget's account list, category list or balances in
the request.

### Optional AI statement import

**Read with AI** uses the same provider configuration as receipt scanning, set up in Manage → AI assistant.
Before each statement upload, Actua shows the provider and endpoint, the number of pages or
images, the data it will send, and an estimate when model pricing is available.
After you approve, it sends one page per request, as either a compressed image or
only the OCR text recognized on your device. The same confirmation applies to
files shared from other apps. Page images and OCR text can contain balances,
account numbers and other personal or financial information from the statement.
The provider is asked to leave identifiers out of its response. Actua does not
send your budget's account list, transaction history or rules with the request.
Imported rows are saved only when you confirm them in the regular review screen.

### Optional AI transaction drafting

The Add Transaction editor can use the same optional AI provider to draft an expense
or income from a description. Actua shows the destination and reference date before
sending the text you entered and that date. Account and category lists stay on your
device, where Actua matches any names the provider returns. The description stays in
the open form on failure so you can retry or continue manually. Suggestions use the
regular transaction editor and are saved only when you tap Save.

### Optional AI spending explanations

When the Spending report compares two actual periods, you can ask the optional AI
provider to identify which category changes contributed most. Actua shows the destination
and the exact aggregate amounts before you send. The provider receives the currency,
the two spending totals, and up to eight category amount pairs and their changes,
labelled with temporary numeric references. Category names, transaction details, and
budget IDs stay on your device. Actua displays and links to the contributing transactions
locally using the report's filters.

### Optional AI category suggestions

From the Uncategorized transaction list, select up to 20 eligible transactions and
ask the configured AI provider for categories. The confirmation shows the destination,
selected payee names and transaction directions, and the active budget's visible
category names, group names and category types. These names can contain personal
information. The request uses temporary numeric references. Amounts, dates, notes,
account information and budget records stay on the device. Approve suggestions to
save them through the regular transaction update flow. Transactions that have
already been categorized stay as they are.

### Optional AI transaction filters

From the filters on Transactions or in an account, you can describe a filter in your own words, such as
"restaurants over $50 last quarter". Each request starts when you press Send, after
Actua shows the destination and the data to be sent: the text you typed, today's date,
and the names of the budget's visible categories and open accounts. In a single account, account
names are not sent. These names and your text
can contain personal information, so avoid typing amounts or names you don't want shared.
Transactions, amounts, balances, notes and budget records stay on the device. Actua
validates the response, matches names to your categories and accounts on the device, and
shows the conditions for you to review before applying them. Nothing is saved to your
budget.

### Optional AI report drafts

From Reports, you can describe a custom report in your own words, such as "monthly
dining spending this year as a line chart". Each request starts when you press Send,
after Actua shows the destination and the data to be sent: the text you typed, today's
date, and the names of the budget's visible categories and category groups and its open
accounts.
Transactions, amounts, balances, notes and budget records stay on the device. Actua
validates the response, matches names on the device and opens the draft in the report
builder. Nothing is saved to your budget until you save the report there.

### Optional AI rule drafts

From the Transactions selection menu, you can ask the configured provider to draft a
rule from the selected transactions. Each request starts when you press Send, after
Actua shows the destination and the data to be sent: the payee names of the selected
transactions (up to 20 different payees) and the names of the budget's visible
categories and their category groups. These names can contain personal information. Amounts, notes, dates, other
transactions and budget records stay on the device. Actua validates the response against
the selected payees and your categories on the device and opens the standard rule editor
for you to review, change and save. Nothing is saved to your budget until you save the
rule.

### Optional AI payee cleanup

In Manage payees, you can select payees and ask the configured provider which of them
look like the same merchant. Each request starts when you press Send, after Actua shows
the destination and the data to be sent: the names of the selected payees (up to 20).
These names can contain personal information. Transaction counts, amounts, notes,
accounts, rules, other payees and transfer payees stay on the device. Actua validates the
response against the selected payees on the device and shows each suggestion with the
transactions and rules it would affect. Nothing changes until you apply a suggestion,
and you can edit its name or dismiss it.

## Other on-device data

Actua keeps app settings, which bank-synced transactions you haven't viewed
yet, how many transactions you've added (so the Google Play version can ask once
whether you'd like to support Actua, and whether it has already asked you to rate
Actua on Google Play), whether Google Play last reported you as
an Actua Supporter and when it was last checked (so the Google Play version can
show cosmetic Supporter extras), the optional nickname you can give the Supporter
greeting and the date it last appeared, and similar display state on your device.
None of it is sent anywhere.
Support Actua purchases and subscriptions are paid and managed by Google Play;
Actua never sees your payment details.
The rating request in the Google Play version uses Google's in-app review sheet, which
Google Play runs; Actua is not told whether you rated or what you wrote. Settings →
About also has a Rate Actua row in the Google Play version that opens the same review sheet;
Actua records nothing when you tap it.

## Contact

Questions about this policy can be sent to
[actua@azimulkabir.com](mailto:actua@azimulkabir.com), or raised as an
issue on [GitHub](https://github.com/azimul-kabir/actua/issues).
