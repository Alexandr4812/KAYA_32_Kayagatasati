# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

KĀYA·32 is a single-module Android app (Kotlin, minSdk 24): an offline reference for the Buddhist practice of determining the four elements through the 32 body parts (Visuddhimagga ch. XI). The UI and all texts exist in Russian, English and Sinhala. Code comments and most commit messages are in Russian.

## Commands

```sh
./gradlew assembleDebug    # APK: app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug     # install on a connected device/emulator
./gradlew lintDebug        # see the JDK note below
```

- There are no tests: no `test`/`androidTest` source sets and no test dependencies.
- `lintDebug` crashes when Gradle runs on JDK 25 (the only error message is the JDK version, `25.0.4.1`). Run it on JDK 17 instead: `JAVA_HOME=$(/usr/libexec/java_home -v 17) ./gradlew lintDebug`. `assembleDebug` works on both.
- The project is also built in an on-device Android IDE (SmartIDE, configured by `.si.json`), which calls plain `gradle assembleDebug`.

## UI: custom Views, not Compose

The entire UI is programmatic Views + Canvas; there are no layout XMLs. The app has no external dependencies, only the Android SDK and Kotlin stdlib (no AndroidX, no Compose); keep it that way.

`MainActivity` is the only activity and does its own navigation. `root` stacks background → `screenBox` → scanlines, and `screenBox` holds `mainView` (tile grid) with either `detailView` (a body part or an element aspect) or `readerView` (`IntroReaderView`) on top. Consequences:

- Changing language or text scale calls `rebuild()`, which recreates every view. State that must survive goes through `rememberPlace()` / `rebuild(restoreReader)`; state that must survive activity recreation also goes in `onSaveInstanceState`.
- On first launch the reader opens as a "gate" that Back cannot dismiss until the user confirms (`intro_seen` pref).

`CyberViews.kt` holds the shared toolkit: the `Cyber` palette, element/origin colours (`Dhatu.color`, `Samutthana.color`), `dp`/`sp`/`tv` helpers, and base widgets (`PlateLayout`, `PanelLayout`, `NeonButton`, `Pressable`).

Text conventions:
- Create text with `Context.tv(...)`, which applies the user's `L10n.scale`. `Context.sp()` is deliberately unscaled, for Canvas glyphs and tile geometry.
- Set `typeface = L10n.body()` on any localized text; Sinhala needs sans-serif instead of the default monospace. For body text also use `L10n.size()` and `L10n.gap()`.

## Data and content

- `Kaya32Data.kt`: language-independent structure (32 parts in order, 6 groups, predominant element, origins, plus the fire and wind aspects). Part `id`s are the join key everywhere: `parts_<lang>.json`, `res/drawable/part_<id>`, user photos, and the saved `done` set. Renaming one breaks saved user data.
- `Content.kt`: loads and caches `res/raw/{parts,method,vipassana}_<lang>.json`, falling back to Russian if a language file is missing, and assembles the reader's two books (samādhi, vipassanā).
- `L10n.kt`: UI strings in three in-code maps (`RU`, `EN`, `SI`), not `strings.xml`. A missing key falls back to Russian, then to the key itself. Longer strings are also inlined as `when (L10n.lang)` in `Content.kt` and `MainActivity.originSentence`, so any text change must be made for all three languages.
- `intro_ru.json` is only a last-resort fallback in `Content.method`, reached if `method_ru.json` is missing.

JSON details:
- `method_*` and `vipassana_*` contain `chapters[]` with `chip`, `title`, `paras[]`; a para is `{n?, t}` or `{kind, items}`. `rev: true` marks text awaiting proofreading and shows a badge.
- `Content.aspectParas` finds the fire/wind text by looking for a chapter whose `chip` contains "343" and splitting it at the para with `n == "344"`. Keep both markers when editing `method_*`.
- In `parts_*`, `formula.earth` / `formula.water` are closing templates with an `{n}` placeholder for the part name; a part's own `tail` overrides them.

Resources are looked up by name with `getIdentifier`, so `raw` files and `part_*` drawables look unused to static analysis and resource shrinking.

Part images resolve in this order: user photo (`filesDir/part_images/<id>.jpg`, via `PartImages`) → bundled `res/drawable/part_<id>` → placeholder `PhotoSlotView`. Only the five parts of group 1 have bundled images so far.

All persistence is in the `kaya32` SharedPreferences: `lang`, `text_scale`, `done`, `intro_seen`.

## Licensing

Translation texts are CC BY-NC-SA 4.0 (OpenTipitaka); application code is MIT. The README is kept in three languages (`README.md` is Russian, plus `README.en.md` and `README.si.md`); update them together.
