# Settings backup

Actua-only convenience (not an Actual feature) for moving to a new phone. It saves this phone's Actua settings to a
separate file, `actua-settings-<date>.actuaset`, so the budget backups stay plain Actual-compatible archives
(`db.sqlite` and `metadata.json`, see [DATABASE_ARCHIVE_PARITY.md](DATABASE_ARCHIVE_PARITY.md)). It never touches the
budget database, sync or the message log. Tracked in [#1962](https://github.com/azimul-kabir/actua/issues/1962).

## Use

Backups → Settings backup.

- **Back up settings** asks for a file password and where to save the file. Keep the password: without it the file cannot be read.
- **Restore settings** asks for the file and its password, shows how many settings it will replace, then applies them.
  Some changes show after Actua is reopened.

## File format

JSON, encrypted with the same password-based `ACTUABKP` container as Google Drive and WebDAV backups (PBKDF2 and
AES-256-GCM). A `version` field lets newer files be refused by older apps instead of misread.

## What is included

An explicit allowlist in `SettingsBackupPolicy`. Anything not listed is never exported and never restored, even if a
hand-edited file names it.

Included: display, home, tab bar, budget list and account detail preferences, category status colours, favourites,
foreign exchange rate preferences, location preferences, screen privacy, app lock (on or off, timeout, hide widget
amounts; Actua stores no PIN), notification capture settings (patterns, keywords, allowed apps) without the review
queue or the automation token, transaction import settings without the history, bank sync on open, the automatic bank sync interval, and the server
address and fallback address (not secrets).

## Never included

Backup passwords; Google Drive and WebDAV sign-in; trusted certificates; the receipt photo folder permission and receipt
account mappings; widgets and the launcher icon; sync status and queues; bank snapshots and bank sync history; per-device prompt counters; Android
permissions such as notification access.

## Optional server login

Off by default. When on, the encrypted file also holds the server token, custom headers and the derived budget encryption
keys. Restoring it with "Also restore server login" re-encrypts them with the new phone's Keystore key and connects
without signing in. Without it, restore only fills in the server address and the person signs in once. Anyone with the
file and its password can use the login, so the export shows a warning.

## Tests

`SettingsBackupCodecTest` covers the round trip, wrong password, corruption, newer versions, that no token, header or
key is present without the toggle, that hand-edited files cannot restore excluded preferences, and that every file
Android's transfer rules exclude is classified as excluded.
