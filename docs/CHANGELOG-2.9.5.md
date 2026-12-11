# 2.9.5 RC1
- Shared reading text uses native inter-word justification; edit fields explicitly opt out.
- Markdown rendering collapses blank paragraph blocks visually, adds spacing only at explicit paragraph end (6dp notes, 10dp article, 18dp before article headings). Storage unchanged.
- Compact shared tags: 11sp, 6×3dp padding, 5dp radius, common tint. Existing click actions retained.
- Insight detail separates metadata from article, promotes H1, places date at end; original copy/share and source disclosure retained.
- Preview measurement uses same justification setting.
- Limitations: Android SDK/device unavailable; CJK justification, line-height span behavior, touch targets and actual appearance require device validation. Sources remain grouped at end, not per section. No database changes.
