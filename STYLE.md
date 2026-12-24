# Style

Material 3, in the calm Google Photos way: the photo is big, and the tools are at the bottom, near the thumb.

## Tokens

All sizes are in [Tokens.kt](app/src/main/java/io/github/sudopydev/imageeditor/ui/theme/Tokens.kt), and all colors in [Theme.kt](app/src/main/java/io/github/sudopydev/imageeditor/ui/theme/Theme.kt). A screen never has its own number or color. If one is missing, add a token.

## Parts

- One main button on a screen, `AppButton`. Everything else is quieter.
- Tools are round buttons in a `ToolRow`, with a name under each. Choices are chips. Amounts are sliders with the number next to them.
- A question or a form is a bottom sheet. Deleting has Undo, not a question.
- A button is at least 48dp. Its name stays on one line and gets smaller when there is no room.
- Wide screens put the tools at the side.
- Every icon button has a name for TalkBack. Icons are Material Symbols, rounded.

## Texts

- Short and simple. A button says what it will do. A message says what happened, and what to do if it failed.
- No em dashes, no technical words, no exception text.
- Hebrew does not turn to a man or a woman: "פתיחת תמונה", not "פתח תמונה".
