<p align="center"><img src="docs/icon.svg" width="88" alt="Image Editor icon: a magic wand with stars"></p>
<h1 align="center">Image Editor</h1>
<p align="center"><b>All the photo tools you need, quick and private, on your phone.</b></p>
<p align="center">Free, no ads, no internet. Android 8 and newer. English and Hebrew.</p>

<p align="center">
  <a href="https://github.com/sudo-py-dev/image-editor/releases/latest/download/ImageEditor.apk"><b>Download</b></a> ·
  <a href="https://sudopydev.vercel.app/tool/image-editor">Website</a> ·
  <a href="#what-it-can-do">Tools</a> ·
  <a href="#how-to-use-it">How to use it</a> ·
  <a href="#privacy">Privacy</a> ·
  <a href="#for-developers">Developers</a>
</p>
<p align="center">
  <a href="https://github.com/sudo-py-dev/image-editor/releases/latest"><img src="https://img.shields.io/github/v/release/sudo-py-dev/image-editor" alt="Latest release"></a>
  <a href="https://github.com/sudo-py-dev/image-editor/actions/workflows/ci.yml"><img src="https://github.com/sudo-py-dev/image-editor/actions/workflows/ci.yml/badge.svg" alt="CI"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-blue" alt="MIT license"></a>
</p>

<p align="center">
  <img src="docs/screenshots/home.jpg" width="240" alt="First screen with a big button, Open a photo, and the last edits">
  <img src="docs/screenshots/tools.jpg" width="240" alt="A photo of an astronaut, and all eight tools under it">
  <img src="docs/screenshots/adjust.jpg" width="240" alt="The Adjust tool, with one slider for brightness">
</p>
<p align="center">
  <img src="docs/screenshots/gradient-dark.jpg" width="240" alt="Text with a gradient on a photo of a coffee cup, in dark mode">
  <img src="docs/screenshots/cutout.jpg" width="240" alt="The same photo without its background">
  <img src="docs/screenshots/filters-hebrew.jpg" width="240" alt="Filters in Hebrew">
</p>

The pictures are drawn by the app's own tests, not taken on a phone. Version 0.0.1 was tested on a phone with Android 17.

## What it can do

| Tool | What is in it |
|---|---|
| **Crop** | Free or fixed shapes, rotate, mirror, flip, straighten, tilt |
| **Adjust** | Auto, light, contrast, color, sharpness, less noise, grain, vignette, curves, and each color alone |
| **Filters** | 20 filters, each with its own strength |
| **Retouch** | Heal a spot, remove a small thing, clone, blur, pixelate |
| **Cutout** | Finds people, then no background, a blur, a color or another photo behind them |
| **Add** | Text, drawing, stickers, shapes, another photo |
| **Frame** | Line, rounded, polaroid, film, double |
| **Colors** | Ready colors and gradients, any color by hand, by its code or from the photo, and your own gradient with up to 6 colors |
| **Collage** | 2 to 9 photos, with layouts, gaps and round corners |

Every step can be undone, and the original photo never changes.

**What does not work well:**

- **Remove** is good for small things on a simple background. A big thing leaves marks.
- **Cutout** looks for people. Sometimes it also takes a cup or an animal. The Keep and Erase brushes fix it by hand.
- Photos over 50 megapixels are made smaller, so the phone does not run out of memory.
- RAW camera files and videos are not supported.

## Install

1. Download [ImageEditor.apk](https://github.com/sudo-py-dev/image-editor/releases/latest/download/ImageEditor.apk). Older versions are in [Releases](https://github.com/sudo-py-dev/image-editor/releases).
2. Open it. Android asks once if your browser may install apps.

To check that an APK is the real one, run `apksigner verify --print-certs ImageEditor.apk`. The certificate's SHA-256 must be:

```
270e50172cc78d223c5e6f88a58148e532d9c31b4d4a173f332c8e78d430e420
```

## How to use it

1. Press **Open a photo**, or share a photo to Image Editor from another app.
2. Press one of the eight tools. **Auto** works at once, and the others open.
3. Change what you want. **Done** keeps it, and **X** takes it away.
4. For more colors, press the paint palette at the start of the color row.
5. Hold the button with two halves to see the original.
6. Press **Save**, and choose to save a copy or to share it. Copies are in Pictures, Image Editor.

Close the app whenever you want. The last 10 edits wait on the first screen, and an unfinished collage waits in **Collage**.

## Privacy

- The app has no internet permission, so your photos cannot leave the phone unless you share them.
- It asks for no permissions. You choose each photo in Android's own photo picker.
- An edit keeps a private copy of its photo inside the app, until you delete the edit or 10 newer ones take its place. An unfinished collage keeps copies too, until you finish or leave it. Removing the app deletes them all.
- The place where a photo was taken is removed from saved copies. You can change this in Settings.
- No ads, no accounts, no tracking. A crash report has no photos or names, and it is sent only if you press send on GitHub.

## Problems and fixes

| Problem | What to do |
|---|---|
| "The photo is too big for the free memory" | Close other apps and try again |
| "No person found" | Choose **Keep brush** and paint what stays |
| The saved photo has no transparent background | Save as PNG or WEBP. JPEG cannot have one |
| Something else | [Tell us](https://github.com/sudo-py-dev/image-editor/issues/new/choose) |

## For developers

Kotlin and Jetpack Compose, with no native code of its own. You need JDK 21 and the Android SDK.

```bash
scripts/init.sh                                    # checks the tools and builds the app once
./gradlew ktlintCheck test lint assembleRelease    # the same checks as CI
./gradlew assemblePreview                          # a small APK to try, next to the real app
```

The rules and the folders are in [AGENTS.md](AGENTS.md), and the look is in [STYLE.md](STYLE.md). Report a security problem as [SECURITY.md](SECURITY.md) says.

## License

[MIT](LICENSE). Icons, the person finder and test photos come from others, see [NOTICE.md](NOTICE.md).
