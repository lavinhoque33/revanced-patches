# Morphe production bugs

## YouTube: Keyboard covers the Ask input ([#196](https://github.com/lavinhoque33/revanced-patches/issues/196))

- Reported on YouTube 21.49.128 with RVX 1.70.0 on Android 16. The input stayed behind the keyboard after
  tapping it; the reporter did not see the issue after clearing app data.
- The keyboard padding correction can discard the bottom margin YouTube computes for a focused text field
  in the translucent navigation layout. Engagement panels now retain that margin while open.
- Device check: turn on Glass navigation bar, then open the stock **Ask** panel on a video. The text field
  should stay visible when the keyboard opens, while the navigation bar should still stay behind the
  keyboard on ordinary search screens.
