from pathlib import Path
s=Path('app/src/main/java/com/pianyu/notes/MainActivity.java').read_text()
assert 'private void taxonomyEntry(' in s
assert 'line.setOnClickListener(v->classify(' in s
assert 'String group=Knowledge.group(entry.name)' in s
assert 'taxonomySection(group)' in s
assert 'd.add(hero,d.label(current.count+" 则笔记"+' in s
assert 'DeepSeek 两次复核' not in s
print('PASS 3.1.8 taxonomy list/detail visual structure and copy')
