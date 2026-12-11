# 2.9.4 RC1
- Based on 2.9.3 RC1. No schema changes.
- Main page header padding 12dp above controls; headerless review/settings content 12dp above content, existing dynamic system insets preserved.
- Review: single-row six-period selector, 48dp touch height, 36dp visible selection; fallback to existing two rows for narrow screens or larger font scale. Selected item fades in; existing graph animation retained.
- Review and insight horizontal page margins 12dp; review summary and topic card padding reduced; five-level heat legend with exact counts on tap; grouped word count below 10000.
- Insight: title removed, history and new insight text actions in toolbar; duplicate archive preview removed; history page and thought search/topic evolution retained.
- Tests: JVM, SQL, static checks and Java/XML syntax only. No Android SDK/device validation. No sliding selection indicator or verified visual screenshots.
