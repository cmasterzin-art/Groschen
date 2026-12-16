# Groschen attribution notice

## Groschen

Groschen is a modified fork of [Actua](https://github.com/azimul-kabir/actua) by
Azimul Kabir, licensed under the [GNU General Public License v3.0](LICENSE).
Changes made in Groschen are released under the same license. Actua was in turn
based on [Actuali](https://github.com/MattFaz/actuali) by Matt Farrell and is a
client for [Actual Budget](https://github.com/actualbudget/actual), created by
James Long; the notices below for those projects are kept unchanged.

Groschen is a personal project, maintained independently. It is not an official
release of, or endorsed or supported by, Actua, Actuali or Actual Budget.
Organizze was used only as a reference for which features a personal finance
app offers; Groschen contains no Organizze code, text, artwork or other assets.

### Pluggy on the device

`app/src/main/java/com/azimulkabir/actua/data/bank/pluggy/PluggyFeed.kt` is a Kotlin translation
of Actual Budget's Pluggy.ai conversion in
`packages/sync-server/src/app-pluggyai/app-pluggyai.ts`, so Groschen can talk to Pluggy without
an Actual server. That code is used under the MIT License:

```
MIT License

Copyright (c) James Long

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

Pluggy and Meu Pluggy are services of Pluggy; Groschen is not affiliated with or endorsed by them.

The remaining sections are Actua's original attribution notice. "Actua" in
them refers to the upstream project, whose code Groschen includes.

# Actua attribution notice

## Actuali for iOS

Actua began as an independent Android reimplementation based on
[Matt Farrell's Actuali for iOS](https://github.com/MattFaz/actuali), which
continues to serve as an important behavioral and implementation reference.

The original project provided the behavioral reference for the budget, account, transaction, synchronization, backup, rules, schedules, reports, settings, and credit-card workflows implemented here. Its source is licensed under the MIT License, copyright 2025–2026 Matt Farrell.

Actua itself is licensed under the [GNU General Public License v3.0](LICENSE).
The MIT-licensed upstream code, migrations and artwork credited in this notice
keep their original copyright notices.

Actua is maintained independently. It is not an official release of, or
endorsed or supported by, the original Actuali iOS project.

## Actual Budget

Actua is a native Android client for [Actual Budget](https://actualbudget.org/)
and includes a Kotlin implementation of behavior derived from [Actual Budget's
open-source repository](https://github.com/actualbudget/actual), particularly
its CRDT synchronization and loot-core packages.

Those portions are MIT-licensed and retain the copyright notice for James Long. Actual Budget is a separate project and does not endorse or support this app.

`app/src/main/resources/actual-migrations/` contains verbatim copies of Actual Budget's SQL
migrations from `packages/loot-core/migrations`, used to upgrade budgets last saved by an older
Actual. They are covered by the same MIT license and copyright notice.

## Catppuccin

The Catppuccin themes under Settings → Extras are based on the
[Catppuccin](https://github.com/catppuccin/catppuccin) palette. Actua is not an
official Catppuccin port and is not endorsed by Catppuccin. The color values come
from the official palette source, [catppuccin/palette](https://github.com/catppuccin/palette)
(`palette.json`, version 1.8.0, commit `07d02aa110ef9eb7e7427afca5c73ba9cf7f8ebd`),
and are copied unchanged into `ui/theme/CatppuccinPalette.kt`.

Where a pair of colors needs more contrast, Actua changes the text color or the tone of
the container, never the named Catppuccin color shown as the accent:

- Text on the accent colors uses Catppuccin's Base or Crust where that reads at WCAG
  AA (4.5:1), and black or white where it does not. That affects 12 of Latte's 14
  accents (all but Mauve and Red).
- The lightest card surface in some flavors is eased towards a neighboring Surface or
  Crust color so that Text stays readable on it, and containers tinted with an accent
  are eased towards Base for the same reason.
- With the Red or Maroon accent, the error color takes a different lightness from the
  accent so that errors do not look like ordinary controls.

Catppuccin is licensed under the MIT License:

> MIT License
>
> Copyright (c) 2021 Catppuccin
>
> Permission is hereby granted, free of charge, to any person obtaining a copy
> of this software and associated documentation files (the "Software"), to deal
> in the Software without restriction, including without limitation the rights
> to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
> copies of the Software, and to permit persons to whom the Software is
> furnished to do so, subject to the following conditions:
>
> The above copyright notice and this permission notice shall be included in all
> copies or substantial portions of the Software.
>
> THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
> IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
> FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
> AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
> LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
> OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
> SOFTWARE.

## Lucide

The icon pack under the category and account icon pickers is a curated subset of
[Lucide](https://lucide.dev/) icons, taken from `lucide-static` version 1.83.0 and converted to Android
vector drawables by `docs/tools/lucide-icons/convert.py`. The list of bundled icons is
`docs/tools/lucide-icons/icons.txt`. Actua is not affiliated with or endorsed by Lucide. Lucide's
license, including the MIT notice for the icons Lucide derived from Feather, is:

> ISC License
>
> Copyright (c) 2026 Lucide Icons and Contributors
>
> Permission to use, copy, modify, and/or distribute this software for any
> purpose with or without fee is hereby granted, provided that the above
> copyright notice and this permission notice appear in all copies.
>
> THE SOFTWARE IS PROVIDED "AS IS" AND THE AUTHOR DISCLAIMS ALL WARRANTIES
> WITH REGARD TO THIS SOFTWARE INCLUDING ALL IMPLIED WARRANTIES OF
> MERCHANTABILITY AND FITNESS. IN NO EVENT SHALL THE AUTHOR BE LIABLE FOR
> ANY SPECIAL, DIRECT, INDIRECT, OR CONSEQUENTIAL DAMAGES OR ANY DAMAGES
> WHATSOEVER RESULTING FROM LOSS OF USE, DATA OR PROFITS, WHETHER IN AN
> ACTION OF CONTRACT, NEGLIGENCE OR OTHER TORTIOUS ACTION, ARISING OUT OF
> OR IN CONNECTION WITH THE USE OR PERFORMANCE OF THIS SOFTWARE.
>
> ---
>
> The following Lucide icons are derived from the Feather project:
>
> airplay, alert-circle, alert-octagon, alert-triangle, aperture, arrow-down-circle, arrow-down-left, arrow-down-right, arrow-down, arrow-left-circle, arrow-left, arrow-right-circle, arrow-right, arrow-up-circle, arrow-up-left, arrow-up-right, arrow-up, at-sign, calendar, cast, check, chevron-down, chevron-left, chevron-right, chevron-up, chevrons-down, chevrons-left, chevrons-right, chevrons-up, circle, clipboard, clock, code, columns, command, compass, corner-down-left, corner-down-right, corner-left-down, corner-left-up, corner-right-down, corner-right-up, corner-up-left, corner-up-right, crosshair, database, divide-circle, divide-square, dollar-sign, download, external-link, feather, frown, hash, headphones, help-circle, info, italic, key, layout, life-buoy, link-2, link, loader, lock, log-in, log-out, maximize, meh, minimize, minimize-2, minus-circle, minus-square, minus, monitor, moon, more-horizontal, more-vertical, move, music, navigation-2, navigation, octagon, pause-circle, percent, plus-circle, plus-square, plus, power, radio, rss, search, server, share, shopping-bag, sidebar, smartphone, smile, square, table-2, tablet, target, terminal, trash-2, trash, triangle, tv, type, upload, x-circle, x-octagon, x-square, x, zoom-in, zoom-out
>
> The MIT License (MIT) (for the icons listed above)
>
> Copyright (c) 2013-present Cole Bemis
>
> Permission is hereby granted, free of charge, to any person obtaining a copy
> of this software and associated documentation files (the "Software"), to deal
> in the Software without restriction, including without limitation the rights
> to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
> copies of the Software, and to permit persons to whom the Software is
> furnished to do so, subject to the following conditions:
>
> The above copyright notice and this permission notice shall be included in all
> copies or substantial portions of the Software.
>
> THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
> IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
> FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
> AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
> LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
> OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
> SOFTWARE.

## Artwork

The original Actuali app icon was designed by
[u/bdownz](https://www.reddit.com/user/bdownz/). Actua's ribbon-and-envelope
icon is a newly rendered treatment closely based on that original design.
The upstream artwork and design contribution remain credited under the
Actuali project's MIT license.

## Design references

Parts of Actua's mobile interaction design were inspired by publicly visible
patterns in [YNAB](https://www.ynab.com/), including aspects of transaction
entry, amount controls, and compact budgeting presentation. These interfaces
were independently designed and implemented in Kotlin and Jetpack Compose for
Actua's Material You interface and Actual Budget data model.

Actua does not include YNAB source code, artwork, logos, or other assets. YNAB
is a separate product and trademark of its respective owner and does not
endorse, sponsor, or support Actua.

## PDFBox Android

Local text extraction from PDF statements uses
[PdfBox-Android](https://github.com/TomRoush/PdfBox-Android), an Android port of Apache PDFBox.
PdfBox-Android and Apache PDFBox are licensed under the Apache License 2.0.

## OkHttp

WebDAV backups use [OkHttp](https://square.github.io/okhttp/), which is licensed under the Apache
License 2.0 and is not modified. It is needed because Android's built-in `HttpURLConnection` rejects the
WebDAV methods PROPFIND, MKCOL and MOVE.

## Google ML Kit

Actua and Groschen use [Google ML Kit](https://developers.google.com/ml-kit) text recognition
(bundled Latin, Chinese, Japanese, Korean and Devanagari models, on-device) to read receipt photos. It is a
proprietary dependency and is included in every Groschen build.

## Trademarks and support

Project names and logos remain the property of their respective owners. Issues
specific to Groschen belong in the [Groschen repository](https://github.com/cmasterzin-art/groschen),
not in the Actua, Actuali or Actual Budget issue trackers.
