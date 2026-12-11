from pathlib import Path
p=Path('app/src/main/java/com/pianyu/notes')
d=(p/'Design.java').read_text();m=(p/'MarkdownReading.java').read_text();a=(p/'MainActivity.java').read_text()
assert 'JUSTIFICATION_MODE_INTER_WORD' not in d
assert 'applyPlain(view,raw,query)' in m
assert 'PlainNoteTypography.display(raw)' in m
assert 'draftEditor.setText(normalizedDraft)' in a and 'PlainNoteTypography.display(initial)' in a
assert 'if(article&&previousStart' in m
print('PASS editor/card/detail shared plain-text rendering and article isolation')
