from pathlib import Path
s=Path('app/src/main/java/com/pianyu/notes/MainActivity.java').read_text()
d=Path('app/src/main/java/com/pianyu/notes/Design.java').read_text()
assert 'confirmRestoreNote(fresh.id)' in s
assert 'confirmRestoreNote(id)' in s
assert '笔记将移出回收站' in s
assert 'SOFT_INPUT_ADJUST_RESIZE' in d
assert '片羽 · 3.1.22' in s
print('PASS trash restore confirmation and dialog keyboard resize contracts')
