from pathlib import Path
s=Path('app/src/main/java/com/pianyu/notes/MainActivity.java').read_text()
assert '个人词库与表达偏好 · ' in s
assert '主动回顾通知 · ' in s
assert '调整阅读样式 · ' in s
assert 'input.setMinLines(4);input.setMaxLines(8);' in s
assert '每天最多提醒一次' in s
assert '片羽 · 3.1.22' in s
print('PASS 3.1.19 settings source checks')
