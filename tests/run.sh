#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
OUT=$(mktemp -d)
trap 'rm -rf "$OUT"' EXIT
src=app/src/main/java/com/pianyu/notes
javac -encoding UTF-8 --release 17 -d "$OUT" \
    "$src"/{Almanac,ApiFailurePolicy,ArchiveInput,Core,DesignTokens,EditHistory,FrostRules,GlassGrade,InsightPresentation,InteractionRules,LiquidRules,LongAudio,MarkdownRules,MaterialRules,MemoryPlan,MotionRules,NavigationState,PlainNoteTypography,PolishRules,QuietMotion,ReadingRules,Related,ReviewStats,SearchRanges,SpaceRules,StabilityRules,Thought,VoiceRepair,VoiceRules}.java \
    tests/{EditorRegressionTest,ApiFailurePolicyTest,ArchiveInputTest,CoreTest,InteractionRulesTest,LiquidRulesTest,MarkdownRulesTest,MaterialRulesTest,MemoryTest,NavigationStateTest,ParseSources,PlainNoteTypographyTest,PolishRulesTest,QuietMotionTest,ReadingRulesTest,ReviewStatsTest,SearchRangesTest,SpaceRulesTest,StabilityRulesTest,ThemeEvolutionTest,V14Test,V23Test,V283Test,VoiceRepairTest,VoiceRulesTest,Release594Test}.java
for test in \
    com.pianyu.notes.EditorRegressionTest \
    com.pianyu.notes.VoiceRepairTest \
    CoreTest \
    ArchiveInputTest \
    NavigationStateTest \
    com.pianyu.notes.MemoryTest \
    com.pianyu.notes.V14Test \
    com.pianyu.notes.QuietMotionTest \
    com.pianyu.notes.InteractionRulesTest \
    com.pianyu.notes.ReadingRulesTest \
    com.pianyu.notes.PolishRulesTest \
    com.pianyu.notes.SpaceRulesTest \
    com.pianyu.notes.VoiceRulesTest \
    com.pianyu.notes.MaterialRulesTest \
    com.pianyu.notes.V23Test \
    com.pianyu.notes.LiquidRulesTest \
    com.pianyu.notes.StabilityRulesTest \
    com.pianyu.notes.MarkdownRulesTest \
    com.pianyu.notes.ReviewStatsTest \
    com.pianyu.notes.V283Test \
    com.pianyu.notes.SearchRangesTest \
    com.pianyu.notes.ApiFailurePolicyTest \
    com.pianyu.notes.PlainNoteTypographyTest \
    com.pianyu.notes.ThemeEvolutionTest \
    com.pianyu.notes.Release594Test
do
    java -cp "$OUT" "$test"
done
java -cp "$OUT" ParseSources app/src/main/java
java -cp "$OUT" ParseSources app/src/androidTest/java
python3 - <<'PYTHON'
from pathlib import Path
from xml.etree import ElementTree as E
files=list(Path('app/src/main').rglob('*.xml'))
for f in files:E.parse(f)
print(f'PASS XML syntax: {len(files)} files')
PYTHON
# Earlier visual snapshots and literal version checks remain in run-legacy.sh.
for test in migration knowledge_sql review_sql scheduler_lint rc3_merge rc8_navigation \
     classification316 insight317 lens322 palette302 taxonomy315 typography312 typography315 typography316
do
    python3 "tests/$test.py"
done
