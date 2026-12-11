from pathlib import Path
import re
base=Path('app/src/main/java/com/pianyu/notes')
k=(base/'Knowledge.java').read_text(); w=(base/'DesktopWidgets.java').read_text(); c=(base/'DesktopCapture.java').read_text(); j=(base/'TagJobs.java').read_text()
groups=re.findall(r'\{"(?:日常生活|个人成长|阅读与文化|社会与时代|知识与创造)",([^\n]+)',k)
assert len(groups)==5
names=[x for group in groups for x in re.findall(r'"([^"]+)"',group)]
assert len(names)==30 and all(len(x)<=4 for x in names),names
assert 'UPDATE tags SET name=? WHERE name=? AND locked=1' in k
assert 'tagName(text)' in k and 'tagName(proposed)' in k
assert 'DesktopWidgets.refresh(this)' in c
assert 'onAppWidgetOptionsChanged' in w and 'review_id' in w
assert '无法准确归类时宁可只选1个' in j
print('PASS 3.1.23 30 tags / migration / widget refresh source checks')
