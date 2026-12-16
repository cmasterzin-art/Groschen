# Actua icon

`actua-icon.svg` is the canonical Actua Cutout artwork.
`actua-icon.png` is its high-resolution raster preview and is used by the repository README.
`actua-play-store.png` is its 512 × 512 Play Store export.

The Android adaptive icon is split into background, foreground and monochrome
drawables under `app/src/main/res`. The foreground and monochrome layers use
native Android vector paths derived directly from the canonical SVG, while the
background remains solid indigo (or the variant colour). Material You recolors the matching monochrome
geometry on Android 13 and later. Keep the foreground inside the adaptive-icon
safe zone.

# Hero and screenshots

`actua-hero.png` and `actua-hero-dark.png` are the README hero for GitHub's light
and dark themes. They carry no buttons or calls to action, since an image can't be tapped; the
README's real Google Play badge sits below them. `screenshots/light/` and `screenshots/dark/` hold framed 720 × 1280
screenshots of the same screens in each theme. All of them were captured from the
built-in demo budget (Manage → Connection & Data → Try demo budget), so they contain
no real financial data. The receipt screens use a synthetic receipt image. Recapture them when
the UI changes noticeably.

They were last captured on 25 Nov 2026 on a 1080 × 2400 display with Android's demo status
bar (9:41, full battery and Wi-Fi), then framed at 720 × 1280. For 3.0 on 1 Dec 2026,
`budget-table`, `budget-accent`, `accounts` and `app-icon` were recaptured and
`category-icons`, `split-percent` and `foreign-currency` added, the same way, with demo emoji
icons on the categories and accounts; every framed image now carries the Cutout badge with a lowercase "actua" wordmark in Inter
Black, as do the heroes and the feature graphic. Write the name as "Actua" in text.
On 12 Dec 2026, for 3.2, `budget-table`, `accounts`, `category-icons`, `add-transaction`,
`split-percent`, `reports` and `bills-calendar` were recaptured in both themes at 1080 × 2400;
the other framed screenshots are from the earlier captures. `widgets.png` (a home-screen widget showcase) and `supporter-extras.png` (a drawn infographic)
are not device captures.

`actua-promo-poster.png` is the poster frame of the README promo video, `actua-promo.mp4`.
The heroes, poster, feature graphic and video carry the Cutout icon since 3.0.

The Google Play listing uses eight of the light screenshots (budget-table, accounts, category-icons,
add-transaction, split-percent, reports, bills-calendar and supporter-extras), copied to
`fastlane/metadata/android/en-US/images/phoneScreenshots/`, and `featureGraphic.png` there, a
1024 × 500 version of the light hero without its Google Play buttons (store graphics must not
carry calls to action). Run the **Google Play Listing Images** workflow after changing them.

# Promo images

`promo/` holds social and announcement images, mostly in 16:9 and square versions at two sizes:
`supporter-extras-*` for the Supporter extras, and `release-<version>-*` for each release (2.8.0, 2.9.0, 3.0.0, 3.1.0, 3.2.0; 3.0.0 also has a dark 16:9 version). The 3.1.0 set is a 16:9 at two sizes, a square, a 1200 × 630 link preview, a 1080 × 1920 story and a seven-slide 1080 × 1350 Instagram carousel and the same slides as a looping 864 × 1080 GIF for Discord, with demo-budget screens and a drawn swipe and Undo illustration. `layout-style-card-vs-flat-1920.png` (1920 × 1720) compares the Card and Flat layout styles on six demo-budget screens. The 3.2.0 set has the same formats with an eight-slide carousel; its AI screens show results from a live provider on the demo budget. They are not used by the
app or the Play listing. The release images use the demo budget's icons and drawn illustrations, never real data.
