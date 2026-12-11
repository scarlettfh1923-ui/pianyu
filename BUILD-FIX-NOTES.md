# v3.3.10 minimal compilation fixes

- `MainActivity.java`: change `freshCount` to `long`, matching `Store.countAfter(long)` return type. Avoid unsafe narrowing.
- `app/build.gradle`: explicitly enable `BuildConfig` generation for `BuildConfig.VERSION_NAME`.
- `MainActivity.java`: merge the two `onActivityResult` overrides into one dispatcher, sending the editor image result to `handleEditorImageResult` and leaving other request-code paths intact. This prevents a duplicate method compilation error and duplicate `super.onActivityResult` calls.

No database or app version changes. This is a source-only patch. APK build and device runtime tests have not been performed in this environment.
