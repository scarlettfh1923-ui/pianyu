import sqlite3
from pathlib import Path
s=Path('app/src/main/java/com/pianyu/notes/Knowledge.java').read_text().split('void mergeManual',1)[1].split('private static String normalizedTag',1)[0]
import re
sql=re.findall(r'd.execSQL\("([^"\n]+)"',s)
d=sqlite3.connect(':memory:');d.executescript('CREATE TABLE note_tags(note INTEGER,tag INTEGER,manual INTEGER,PRIMARY KEY(note,tag)); CREATE TABLE tag_excluded(note INTEGER,tag INTEGER); CREATE TABLE tag_alias(old_tag INTEGER,new_tag INTEGER,name TEXT); CREATE TABLE tags(id INTEGER,locked INTEGER); INSERT INTO tags VALUES(1,0),(2,0); INSERT INTO note_tags VALUES(1,1,1),(1,2,0),(2,1,0),(3,1,1); INSERT INTO tag_excluded VALUES(3,2);')
d.execute(sql[0],(2,1,2));d.execute(sql[1],(2,1));assert d.execute('SELECT note,manual FROM note_tags WHERE tag=2 ORDER BY note').fetchall()==[(1,1),(2,0)]
print('PASS RC3 merge preserves manual assignment and target exclusion')
