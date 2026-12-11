from pathlib import Path
s=Path("app/src/main/java/com/pianyu/notes/MainActivity.java").read_text()
assert 'if(searchMode&&query.isEmpty()){d.gap(content,LG);' in s
assert '试试更短的关键词' in s
assert '编辑这则笔记' in s
assert 'String normalizedDraft=PlainNoteTypography.display(initial)' in s
assert 'draftEditor.setSelection(normalizedDraft.length())' in s
assert 'Core.count(normalizedDraft)' in s
assert "versionCode 101; versionName '3.2.3'" in Path('app/build.gradle').read_text()
print('PASS 3.1.9 search/detail/editor source contracts')
