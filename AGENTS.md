# Image Editor: rules for contributors and AI agents

A small, private photo editor for Android. No internet, no permissions, no ads.

## Commands

```bash
./gradlew ktlintFormat                                         # fix the style
./gradlew ktlintCheck test lint assembleRelease assemblePreview  # all checks, before each commit
```

The tests also draw each screen into `build/pictures/`: light, dark, Hebrew, small, sideways, tablet and large text. After a change on a screen, open them and look.

## Folders

All in `app/src/main/java/io/github/sudopydev/imageeditor/`:

| Folder | What is in it |
|---|---|
| `edit` | What an edit is: plain data and undo. No Android |
| `image` | How an edit becomes a picture: colors, retouch, person finder, text, frames |
| `files` | Reading photos, keeping edits, saving copies |
| `editor`, `home`, `collage`, `settings`, `crash` | One screen each, with its ViewModel |
| `ui` | Shared parts of screens, and `ui/theme` with the tokens |

`MainActivity` and `AppScreens` choose the screen. A screen gets state and events, and never touches files.

## Rules

- `val`, not `var`. No `!!`. A real exception has a `// why:` note.
- Short files, about 200 lines, one job each.
- An edit is a list of values, and the picture is always drawn again from the original. Never change the original.
- Heavy work is off the main thread. The thread, the clock and the files are passed in, so tests can change them.
- Each action has a catch-all, also for `OutOfMemoryError`, and says in simple words what went wrong.
- Nothing the person did is lost: not by rotation, Back or closing the app. Undo instead of "Are you sure?".
- All text is in `strings.xml`, in English and in Hebrew.
- No new permission and no internet. Ask first before adding a library.
- No dead code. Removing a feature removes its strings, icons and tests too.
- Never commit a key or password. Only `test.p12` is allowed: it signs test builds and is worth nothing. Never sign a release with it.
- A fix starts with a test that fails.

The look and the texts: [STYLE.md](STYLE.md).
