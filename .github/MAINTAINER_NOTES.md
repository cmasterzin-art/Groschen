# Community setup

Issue forms, the PR template and AGENTS.md are adapted from
[MattFaz/actuali](https://github.com/MattFaz/actuali) for Actua. Ensure the
`bug`, `enhancement`, and `dependencies` labels exist. The PR risk workflow
creates and maintains its own `risk:low`, `risk:medium`, and `risk:high` labels.

## Android CI

`Android CI / build-test-lint` runs on PRs to main and pushes to main. It installs
JDK 25 and SDK 37 and runs `assembleDebug`, `testInstrumentedUnitTest` and
`lintDebug`. It uploads diagnostic reports, not signed releases. There are no
repository secrets or write permissions in this workflow.

`Android Compatibility` runs the connected instrumentation suite on representative
emulators for API 28 / Android 9, API 35 / Android 15, and API 36 / Android 16.
This makes the advertised Android 9+ floor repeatable in CI while also exercising
a middle platform and the newest emulator image available on GitHub-hosted runners.
SDK 37 compilation remains covered by Android CI; API 37 emulator coverage can be
added when Google publishes an installable system image. The matrix is parallel,
fail-fast is disabled, and each API uploads its instrumentation reports for
troubleshooting. Run the same suite locally with an emulator/device using
`./gradlew connectedInstrumentedAndroidTest`.

After successful GitHub runs, select the build-test-lint and compatibility checks
in the main branch ruleset if they should be required for merging.

Release metadata changes on `main` run the Android Release workflow. It
builds and validates the persistently signed release APK, creates the version tag and
GitHub prerelease, copies that version's `CHANGELOG.md` section into the release
description, and attaches one APK: `Actua-v<version>.apk`, the `playstore` build signed with the
release key (certificate SHA-256 `2a37719a0770ce4e03f3c080bd9d780c22300e28db678823b5595c9ad55753cc`).
Releases up to 2.8.0 also shipped a Direct Full build under that name with the same key, so those
installs update in place. Keep the `Actua-v<version>.apk` name stable, because Obtainium and
existing download links use it. Google Play re-signs its install with its own key
(`e3a3731c83f4b09aa8da181735379dd7e4ab8993a3d775220e50d8189bc66a21`), so a Play install and a GitHub
APK cannot update each other. Actua is
not distributed through F-Droid. For a stable version (no `-beta.`/`-alpha.`/`-rc.`
suffix) it first uploads the signed `.aab` to Google Play's production track, with that version's
`changelogs/<versionCode>.txt` of every language folder (en-US, en-CA, fr-FR, de-DE, it-IT, ja-JP, ru-RU, zh-CN, es-ES, pt-BR) as that language's "What's new"; Play publishes it once Google's review passes
(Managed publishing is off). A failed upload, a missing "What's new" file in any language or a missing
`PLAY_SERVICE_ACCOUNT_JSON` stops the run before the GitHub release or the
Discord post. The `.aab` is also kept as the `Actua-v<version>-aab` artifact (90 days). Right
after the upload, the same stable-release run also syncs the Play title, short description and full
description of every language from `fastlane/metadata/android/<language>/` through the `update-play-listing-text` action
(it changes nothing when they already match). That step does not stop the release: if it fails, the
run still publishes the GitHub release and the Discord post, and ends with a
warning annotation and a job-summary note; run **Google Play Listing Text** with "apply" to retry. To
re-run a release Play already has, run the workflow manually with "Upload a stable release to
Google Play" turned off. Update `versionCode`, `versionName`, and `CHANGELOG.md` together for
each release.

Because ordinary PRs also append to `CHANGELOG.md`'s Unreleased section (and can touch
`docs/releases/**`), the workflow's push trigger alone can't tell a release-prep push from a
regular one. A `check-version-bump` job runs first and compares `versionCode` in
`app/build.gradle.kts` against the previous commit on `main`; the actual build-and-publish job
only proceeds when that changed (a manual `workflow_dispatch` run always proceeds). A PR that
only edits the changelog's Unreleased section no longer re-publishes the current release.

### Release preparation checklist

Every release follows this sequence:

1. Open a release-prep issue first (per AGENTS.md's issue-before-branch rule), scoped to
   everything merged since the previous release.
2. Bump `versionCode` (+1) and `versionName` together in `app/build.gradle.kts`.
3. Add a `## [<version>]` section to `CHANGELOG.md` in the existing
   Added/Changed/Fixed/Safety format, moving the Unreleased section's entries
   under it. Entries should already be concise one-liners with a linked PR
   reference per AGENTS.md; trim any that aren't before release.
4. Add a dedicated `docs/releases/<version>.md` file: a one-line summary, the
   feature/fix breakdown, compatibility/safety notes, and a "Since beta N" list of the
   merged PRs, matching the structure of the existing files in that directory.
5. Sweep every markdown doc in the repo for staleness against what actually shipped, not
   just the version files above. `README.md`'s feature summary, `docs/FEATURES.md`'s full feature list and `BACKEND_PARITY.md`'s
   implementation-boundary tracking (required by AGENTS.md whenever the implementation
   boundary changes) are the most commonly missed spots.
6. Add or update `RELEASE_SMOKE_TEST.md` checklist items for any new user-facing behavior
   in the release that isn't already exercised by an existing item.
7. Add `fastlane/metadata/android/<language>/changelogs/<versionCode>.txt` for **every** language folder
   (en-US, en-CA, fr-FR, de-DE, it-IT, ja-JP, ru-RU, zh-CN, es-ES, pt-BR), the store's "What's new"
   text, which the build also bundles into the app for its one-time What's new card after an update (the build fails without the en-US file; a missing translation falls back to English; 500 characters at most: short bullets, one change each, about six words or fewer, no
   implementation details), and update the store listing descriptions in every language folder when
   features change. The release stops if any language is missing its file. When the UI changes noticeably, refresh `images/phoneScreenshots/` (2–8 PNGs,
   from `artwork/screenshots/light/`) and `images/featureGraphic.png` (1024 × 500, no calls to
   action), then run the **Google Play Listing Images** workflow to upload just those images.
   A stable release publishes `title.txt`, `short_description.txt` and `full_description.txt` to
   Google Play automatically (see below), so keep them current in the release PR: title 30, short
   description 80 and full description 4000 characters at most. To change them between releases, run
   the **Google Play Listing Text** workflow: it first compares the files with the live listing and
   prints what would change, and publishes only when run again with "apply" turned on. It only
   touches those three fields, never the images, release notes or any release.
   `PRIVACY.md` must stay accurate for the Play Data safety form and any
   permission declarations.
8. Open the release PR linked to that issue. Merging it to `main` triggers the Android
   Release workflow's build-and-publish job, since it bumps `versionCode` in
   `app/build.gradle.kts` — the signal `check-version-bump` looks for.

The release workflow requires one long-lived signing key. Generate and back up
the keystore outside the repository, then configure these GitHub Actions secrets:

- `ACTUA_RELEASE_KEYSTORE_BASE64`: the base64-encoded keystore file
- `ACTUA_RELEASE_STORE_PASSWORD`: the keystore password
- `ACTUA_RELEASE_KEY_ALIAS`: the key alias
- `ACTUA_RELEASE_KEY_PASSWORD`: the key password
- `SITES_DISPATCH_TOKEN`: a fine-grained token limited to `azimul-kabir/actua-website` and
  `azimul-kabir/azimul-kabir.github.io` with Contents read and write. After a stable release the
  workflow sends them an `app-released` event so both sites show the new version right away;
  without it they catch up on their hourly schedule. It expires, so renew it before then.
- `PLAY_SERVICE_ACCOUNT_JSON`: the JSON key of a Google Cloud service account (with the Google
  Play Android Developer API enabled) invited in Play Console → Users and permissions with
  Actua's "Release to production…", "Release apps to testing tracks" and "Manage store presence"
  permissions only

Never commit the keystore or its passwords. Losing them means future APKs cannot
upgrade installations signed with that key. Rotating the key also requires users
to uninstall the existing app unless distribution has moved to Google Play with
an approved signing-key upgrade.

On macOS, create the key once and keep the file in a private backed-up location:

```sh
mkdir -p "$HOME/Documents/Actua-Signing"
keytool -genkeypair -v \
  -keystore "$HOME/Documents/Actua-Signing/actua-release.jks" \
  -alias actua -keyalg RSA -keysize 4096 -validity 10000
base64 < "$HOME/Documents/Actua-Signing/actua-release.jks" | tr -d '\n' | pbcopy
```

Paste the clipboard value into `ACTUA_RELEASE_KEYSTORE_BASE64`. Save the two
passwords and alias in a password manager, add the other three secrets, and keep
an encrypted backup of the keystore somewhere other than the Mac.

## Zero-cost pull-request review

The default review path has no paid service dependency:

- Android CI builds the debug APK, runs JVM regression tests, and runs lint.
- Android Compatibility runs connected instrumentation across API 28, 35, and 36.
- PR Risk Classification applies a risk label from touched paths without
  checking out or executing PR code.
- Dependabot opens weekly Gradle and GitHub Actions update PRs.
- CODEOWNERS requests maintainer review for sensitive project areas.

Dependabot groups Android platform and Kotlin/Compose updates separately from
CI-action updates so compatible changes are reviewed together without combining
runtime libraries with unrelated workflow changes. Dependency update PRs still
run the normal Android CI and compatibility checks; Dependabot does not merge
them automatically.

The version catalog intentionally pins the Android Gradle Plugin, Kotlin Compose
plugin, Compose BOM, AndroidX runtime libraries, WorkManager, and PDFBox to
stable versions that build together. Upgrade those pins as a tested set when
their compatibility constraints require it; do not adopt preview releases just
to remove a stale-version warning. Gradle runtime JDK 25 and app bytecode
target Java 17 are likewise deliberate and are validated by the committed
wrapper and CI workflows.

Use branch protection or a main-branch ruleset to require the Android CI check
and at least one approving review before merge. Treat `risk:high` as a prompt
for deeper manual review of sync, database, financial, security, migration, or
workflow behavior. Dependabot proposes updates but does not merge them.

GitHub dependency review is not configured because its dependency-review action
requires the repository dependency graph, which may not be available for this
project. Dependabot and the Gradle build remain the free dependency safeguards.

## Optional: Codex GitHub review with ChatGPT Plus

Connect this repository in Codex cloud and enable Code review in Codex settings.
Request a review with `@codex review` in a PR comment, or enable Automatic reviews.
Codex reads the repository's AGENTS.md review rules. This uses your Codex plan
allowance and does not require an OpenAI API key or Claude subscription/token.
See [official setup instructions](https://learn.chatgpt.com/docs/third-party/github)
and [current plan limits](https://learn.chatgpt.com/docs/pricing).
Account connection and review settings must be configured separately; committing
repository files does not enable the hosted integration. Start with manual
reviews to control plan usage. Actua has no repository-hosted paid AI review
workflow and requires no OpenAI or Anthropic API key.
