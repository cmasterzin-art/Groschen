# Lucide icon pack

The Supporter icon pack for categories and accounts ([#1888](https://github.com/azimul-kabir/actua/issues/1888))
is a curated subset of [Lucide](https://lucide.dev/) (ISC; see [NOTICE.md](../../../NOTICE.md)).

- [`icons.txt`](icons.txt) is the curated list: one Lucide name per line, in picker order.
- [`convert.py`](convert.py) downloads the pinned `lucide-static` tarball, checks its sha512, reads
  `icon-nodes.json` and `tags.json` from it in memory, and writes:
  - `app/src/main/res/drawable/lucide_<name>.xml`: one vector drawable per icon. Lucide's circles,
    rects, lines, ellipses and polylines become path data, and path data is rewritten with explicit
    separators. Strokes keep Lucide's 2px width and round caps and joins, and are drawn black so that
    Compose's `tint` colors them with the theme.
  - `app/src/main/java/com/azimulkabir/actua/ui/components/LucideIconSet.kt`: the registry (name,
    drawable and up to eight search keywords from Lucide's tags).

  Drawables for names removed from the list are deleted. The output depends only on the pinned
  release and `icons.txt`.

```sh
python3 -I docs/tools/lucide-icons/convert.py            # regenerate
python3 -I docs/tools/lucide-icons/convert.py --check    # fail if the committed files differ
# Where Python has no CA certificates, download the tarball with curl and pass it in:
curl -sO https://registry.npmjs.org/lucide-static/-/lucide-static-1.83.0.tgz
python3 -I docs/tools/lucide-icons/convert.py --tarball lucide-static-1.83.0.tgz
```

Stored icon keys use the stable Lucide name (`lucide:utensils`), never a resource ID. When updating
Lucide, change `LUCIDE_VERSION` and `TARBALL_SHA512` together, then check that every listed name still
exists; Lucide renames icons now and then. A stored name that drops out of the set shows no icon
instead of failing. `LucideIconsTest` checks that the registry matches `icons.txt`.
