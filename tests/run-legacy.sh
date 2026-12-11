#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
OUT=$(mktemp -d); trap 'rm -rf "$OUT"' EXIT
javac --release 17 -d "$OUT" app/src/main/java/com/pianyu/notes/Core.java app/src/main/java/com/pianyu/notes/ArchiveInput.java app/src/main/java/com/pianyu/notes/NavigationState.java tests/NavigationStateTest.java tests/CoreTest.java tests/ArchiveInputTest.java app/src/main/java/com/pianyu/notes/MemoryPlan.java app/src/main/java/com/pianyu/notes/Related.java tests/MemoryTest.java app/src/main/java/com/pianyu/notes/LongAudio.java app/src/main/java/com/pianyu/notes/Thought.java app/src/main/java/com/pianyu/notes/Almanac.java tests/V14Test.java tests/ParseSources.java app/src/main/java/com/pianyu/notes/QuietMotion.java tests/QuietMotionTest.java app/src/main/java/com/pianyu/notes/InteractionRules.java tests/InteractionRulesTest.java app/src/main/java/com/pianyu/notes/ReadingRules.java tests/ReadingRulesTest.java app/src/main/java/com/pianyu/notes/DesignTokens.java app/src/main/java/com/pianyu/notes/PolishRules.java tests/PolishRulesTest.java app/src/main/java/com/pianyu/notes/SpaceRules.java tests/SpaceRulesTest.java app/src/main/java/com/pianyu/notes/VoiceRules.java tests/VoiceRulesTest.java app/src/main/java/com/pianyu/notes/MaterialRules.java tests/MaterialRulesTest.java app/src/main/java/com/pianyu/notes/GlassGrade.java app/src/main/java/com/pianyu/notes/MotionRules.java tests/V23Test.java app/src/main/java/com/pianyu/notes/LiquidRules.java tests/LiquidRulesTest.java app/src/main/java/com/pianyu/notes/StabilityRules.java tests/StabilityRulesTest.java app/src/main/java/com/pianyu/notes/MarkdownRules.java tests/MarkdownRulesTest.java app/src/main/java/com/pianyu/notes/ReviewStats.java tests/ReviewStatsTest.java app/src/main/java/com/pianyu/notes/FrostRules.java app/src/main/java/com/pianyu/notes/InsightPresentation.java tests/V283Test.java app/src/main/java/com/pianyu/notes/SearchRanges.java tests/SearchRangesTest.java
javac --release 17 -cp "$OUT" -d "$OUT" app/src/main/java/com/pianyu/notes/VoiceRepair.java tests/VoiceRepairTest.java
java -cp "$OUT" com.pianyu.notes.VoiceRepairTest
java -cp "$OUT" CoreTest
java -cp "$OUT" ArchiveInputTest
java -cp "$OUT" NavigationStateTest
java -cp "$OUT" com.pianyu.notes.MemoryTest
java -cp "$OUT" com.pianyu.notes.V14Test
java -cp "$OUT" com.pianyu.notes.QuietMotionTest
java -cp "$OUT" com.pianyu.notes.InteractionRulesTest
java -cp "$OUT" com.pianyu.notes.ReadingRulesTest
java -cp "$OUT" com.pianyu.notes.PolishRulesTest
java -cp "$OUT" com.pianyu.notes.SpaceRulesTest
java -cp "$OUT" com.pianyu.notes.VoiceRulesTest
java -cp "$OUT" com.pianyu.notes.MaterialRulesTest
java -cp "$OUT" com.pianyu.notes.V23Test
java -cp "$OUT" com.pianyu.notes.LiquidRulesTest
java -cp "$OUT" com.pianyu.notes.StabilityRulesTest
java -cp "$OUT" com.pianyu.notes.MarkdownRulesTest
java -cp "$OUT" com.pianyu.notes.ReviewStatsTest
java -cp "$OUT" com.pianyu.notes.V283Test
java -cp "$OUT" com.pianyu.notes.SearchRangesTest
javac --release 17 -d "$OUT" app/src/main/java/com/pianyu/notes/ApiFailurePolicy.java tests/ApiFailurePolicyTest.java
java -cp "$OUT" com.pianyu.notes.ApiFailurePolicyTest
python3 tests/migration.py
python3 tests/knowledge_sql.py
python3 tests/review_sql.py
python3 tests/design_lint.py
python3 tests/scheduler_lint.py
java -cp "$OUT" ParseSources app/src/main/java
java -cp "$OUT" ParseSources app/src/androidTest/java
python3 - <<'PY'
from pathlib import Path
from xml.etree import ElementTree as E
files=list(Path('app/src/main').rglob('*.xml'))
for f in files:E.parse(f)
print(f'PASS XML syntax: {len(files)} files')
PY

python3 tests/navigation296.py

python3 tests/batch297.py

python3 tests/refinement298.py

python3 tests/rc3_merge.py

python3 tests/rc8_navigation.py

python3 tests/stability301.py

python3 tests/palette302.py

python3 tests/widget309.py

python3 tests/release310.py

python3 tests/audit314.py

python3 tests/typography315.py

OUT2=$(mktemp -d); trap 'rm -rf "$OUT2"' EXIT
javac --release 17 -d "$OUT2" app/src/main/java/com/pianyu/notes/PlainNoteTypography.java tests/PlainNoteTypographyTest.java
java -cp "$OUT2" com.pianyu.notes.PlainNoteTypographyTest
python3 tests/typography316.py
python3 tests/taxonomy318.py

python3 tests/ui319.py

python3 tests/ui320.py

python3 tests/polish311.py

python3 tests/typography312.py

python3 tests/taxonomy315.py

python3 tests/classification316.py

python3 tests/insight317.py

python3 tests/settings319.py

python3 tests/settings320.py

python3 tests/widget321.py

python3 tests/widget322.py

python3 tests/widget_tag_323.py

python3 tests/tag_precision324.py

python3 tests/widget_refresh325.py
OUT3=$(mktemp -d); trap 'rm -rf "$OUT3"' EXIT
javac --release 17 -d "$OUT3" app/src/main/java/com/pianyu/notes/Core.java app/src/main/java/com/pianyu/notes/Related.java app/src/main/java/com/pianyu/notes/Thought.java tests/ThemeEvolutionTest.java
java -cp "$OUT3" com.pianyu.notes.ThemeEvolutionTest

python3 tests/topic_ui327.py

python3 tests/health32.py



python3 tests/center_capture323.py
