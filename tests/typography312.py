from pathlib import Path
root=Path('app/src/main/java/com/pianyu/notes')
assert 'PlainNoteTypography.display(raw)' in (root/'MarkdownReading.java').read_text()
assert 'PlainNoteTypography.display(initial)' in (root/'MainActivity.java').read_text()
assert 'if(!article){applyPlain(view,raw,query);return;}' in (root/'MarkdownReading.java').read_text()
assert 'bodyStyle(e)' in (root/'Design.java').read_text()
print('PASS single-line-break presentation shared by card/detail/editor opening')
