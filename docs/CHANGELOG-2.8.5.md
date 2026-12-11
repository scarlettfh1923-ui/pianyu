# v2.8.5 RC1 — UI alignment and controls
Baseline: v2.8.4 RC1. versionCode 33. No database, archive, AI, signing or motion changes.
- WrappingRow vertically centers mixed-height children per line; preserves RTL and wrapping.
- BalancedToolbar includes side margins in title width and placement, centers within padded content.
- Shared text buttons and glyphs request 48dp minimum dimensions; chips and buttons are keyboard-focusable. Explicit parent constraints still apply.
- Decorative settings chevron excluded from accessibility traversal.
- Added two pure Java alignment assertions; full existing tests/run.sh passed. See TEST-RESULTS-2.8.5.txt.
- Android SDK/Gradle/ADB unavailable: no Android type checking, APK build, emulator, device or visual verification. RC1 only. Verify narrow screens, large font, mixed-height tags and keyboard navigation before release.
