from pathlib import Path
s=Path('app/src/main/java/com/pianyu/notes/MainActivity.java').read_text()
assert 'd.subheading("探索与回顾")' in s
assert 'd.subheading(month)' in s
assert '可以从洞察首页选择时间范围' in s
assert 'd.subheading("洞察依据")' in s
assert '部分来源已不可用，以下仅显示仍然存在的笔记。' in s
assert 'openInsightPage(()->showInsight(x),parent)' in s
assert 'insightNoteReturn=()->showThread(x,t)' in s
print('PASS insight page visual structure and navigation regression')
