# 2.9.1 RC1
- Remove default home filter chips; favorites entry in My, active filter can be cleared.
- Notebook label follows date; single-line ellipsis, existing filter action retained.
- Six-line preview, independent bounded StaticLayout detection, left aligned control, height animation.
- Reading renderer compacts consecutive blank paragraphs to an 8dp gap, including existing imported notes. Raw storage and import dedup keys unchanged. Applies to non-article Markdown reading generally; intentional multiple blank lines are visually compacted, not deleted.
- Title 26sp, metadata 12sp, normal line spacing 1.45, composer minimum 56dp (actual size depends on controls). Existing dock inset retained.
- No Android SDK/device: syntax and desktop tests only. Arrow changes glyph, not animated rotation; collapse scroll anchoring not separately implemented or verified. No APK.
