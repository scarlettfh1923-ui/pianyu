# v2.8.6 RC1
Baseline: v2.8.5 RC1. versionCode 34.
- Save/restore expanded card IDs (bounded to 2048), opened note, editor cursor and detail scroll offset through Activity saved state. Existing persisted draft remains source of editor text.
- Restore trash navigation when possible; missing notes fall back to main screen.
- Reject stale deferred scroll callbacks using generation and current view checks.
- Settle tab transition on stop, remove outgoing layer, reset incoming transforms. Existing motion durations and easing unchanged.
- No database, API or recording changes.
Verification: tests/run.sh exits 0; see report. No Android SDK/Gradle/device available; Android type checking, lifecycle recreation, animation and visual behavior remain unverified. Nested review/insight routes and detail disclosure state are not restored by this patch. Saved state is not guaranteed after force-stop. Expanded IDs above cap are not restored.
