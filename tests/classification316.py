from pathlib import Path
s=Path('app/src/main/java/com/pianyu/notes/MainActivity.java').read_text()
section=s[s.index('private void classificationDetail(int offset)'):s.index('private void chooseNotebook(')]
assert 'LinearLayout hero=d.card()' in section
assert 'name.setMaxLines(2)' in section
assert '相关记录' in section
assert '基础标签' in section and '成长标签' in section
assert 'restoreScroll(pageScroll,offset,0,0)' in section
assert 'for(Store.Note n:notes)noteCard(n)' in section
print('classification316: PASS')
