# KĀYA·32 — Kāyagatāsati

[Русский](README.md) · **English** · [සිංහල](README.si.md)

A reference for the practice of determining the four elements by means of the 32 parts
of the body (Visuddhimagga, ch. XI).

## Features
- 32 body parts in the order of Visuddhimagga VIII: four pentads and two hexads
- For each part: the predominant mahābhūta, its origins (OpenTipitaka §351),
  the canonical description (OpenTipitaka §§311–342), and an image slot
- Full text of chapter XI (OpenTipitaka §§306–360) with chapter navigation
- “Image remembered” marks with saved progress
- Three languages for both interface and texts, switchable on the fly

## Build
The project builds in an offline Android IDE (Kotlin Compiler Offline / SmartIDE):

    gradle assembleDebug

The Gradle files are configured for the IDE environment (local repository, its own aapt2).
There are no external dependencies — only the Android SDK and the Kotlin stdlib.
Jetpack Compose is not used: the entire UI is custom Views + Canvas.

## Licences

Translation texts: CC BY-NC-SA 4.0 (OpenTipitaka).

Application code: MIT.

## Authors

Bhikkhu Asankhata Rusiave

Bhikkhu Samittha

Suleimanov Maksim

[Монастырь Читтавивека](https://samatha-vipassana.com/en)

Contact: asankhatabhikkhu@gmail.com