from pathlib import Path
s=Path('app/src/main/java/com/pianyu/notes/MainActivity.java').read_text()
v=Path('app/src/main/java/com/pianyu/notes/ReviewVisual.java').read_text()
assert '这段时间还没有记录' in s
assert '这些笔记尚未形成可展示的主题分类' in s
assert 'd.subheading(title)' in s
assert '这个时段暂无笔记' in s
assert '继续加载后面的笔记' in s
assert 'cell.setEnabled(b.notes>0)' in v
assert 'row.setMinimumHeight(d.dp(CONTROL))' in v
assert "versionCode 101; versionName '3.2.3'" in Path('app/build.gradle').read_text()
print('PASS review home / review collection / chart accessibility contracts')
