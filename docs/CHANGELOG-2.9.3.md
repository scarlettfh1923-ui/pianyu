# 2.9.3 RC1
- Remove paragraph-wide LineHeightSpan mutation; collapse blank paragraphs in preview to a single newline without modifying stored text. Separate 6–8dp paragraph spacing deferred pending Android layout testing.
- Reduce body spacing multipliers to 1.15/1.22, note page inset to 12dp, note padding to 14dp, list gap to 10dp.
- Plain expand/collapse text; remove inherited 48dp minimum height, retain padding. Touch target and animation need device verification.
- Use inset seek track and small round thumb; retain audio strip height and playback behavior.
- Existing host test suite passes. Android compilation, rendering, accessibility and scroll compensation not verified.
