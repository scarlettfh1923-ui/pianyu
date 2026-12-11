import sqlite3
from pathlib import Path
import re
p=Path('app/src/main/java/com/pianyu/notes')
s=(p/'Knowledge.java').read_text();sql=re.search(r'reviewTags\(long start,long end\)\{return entries\("([^"]+)"',s).group(1)
d=sqlite3.connect(':memory:');d.executescript('CREATE TABLE notes(id INTEGER PRIMARY KEY,created INTEGER,deleted INTEGER,starred INTEGER);CREATE TABLE tags(id INTEGER PRIMARY KEY,name TEXT,color INTEGER,manual INTEGER,locked INTEGER);CREATE TABLE note_tags(note INTEGER,tag INTEGER,manual INTEGER,PRIMARY KEY(note,tag));INSERT INTO notes VALUES(1,10,0,1),(2,19,0,0),(3,20,0,1),(4,15,1,1),(5,9,0,1);INSERT INTO tags VALUES(1,"主题甲",0,0,0),(2,"主题乙",0,1,1);INSERT INTO note_tags VALUES(1,1,0),(2,1,0),(2,2,1),(3,1,0),(4,1,0),(5,1,0);')
rows=d.execute(sql,(10,20)).fetchall();assert [(r[0],r[3]) for r in rows]==[(1,2),(2,1)]
print('PASS review SQL: scoped tag counts exclude trash and end boundary')
source=(p/'Store.java').read_text().split('List<Note> reviewNotes(',1)[1].split('private Note read',1)[0]
where=re.search(r'String where="([^"]+)"',source).group(1);tag=re.search(r'where\+="( AND EXISTS[^"\n]+)"',source).group(1);favorite=re.search(r'where\+="( AND starred=1)"',source).group(1)
assert d.execute('SELECT id FROM notes WHERE '+where+tag+favorite,(10,20,1)).fetchall()==[(1,)]
assert d.execute('SELECT id FROM notes WHERE '+where,(10,20)).fetchall()==[(1,),(2,)]
print('PASS review SQL: range, tag and favorite drill-down share scope')
