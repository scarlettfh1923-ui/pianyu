# 2.8.8 RC1
- Manual insight uses a single time snapshot for the range and includes analyzed body character counts.
- Manual insight checks credential generation during progress and before saving.
- Unknown historical period values no longer index outside the period label array.
- ReviewStats.finish resets derived peak/streak before recalculation.
- About label corrected from stale 2.8.4; versionCode 36.
- Added manual count metadata regression assertion; updated date-range static assertion for fixed clock.
- No database, visual style, animation or history format migration. Full Android build, device tests, live API and deeper navigation restoration not verified. Credential checks are cooperative, not atomic with database writes.
