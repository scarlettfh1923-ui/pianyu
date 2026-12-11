from pathlib import Path
s=Path('app/src/main/java/com/pianyu/notes/MainActivity.java').read_text()
assert 'private LinearLayout taxonomyGroup()' in s
assert 'if(group.getChildCount()>0)d.divider(group)' in s
assert 'taxonomyEntry(groupedRows,entry,true)' in s
assert 'taxonomyEntry(groupedRows,entry,false)' in s
assert 'd.addListCard(content,card)' not in s[s.index('private LinearLayout taxonomyGroup()'):s.index('private void knowledgePage(boolean tags)')]
print('PASS grouped taxonomy surface and single dividers')
