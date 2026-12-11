from pathlib import Path
import sqlite3,re
p=Path('app/src/main/java/com/pianyu/notes')
s=(p/'Store.java').read_text(); k=(p/'Knowledge.java').read_text(); j=(p/'TagJobs.java').read_text()
c=sqlite3.connect(':memory:')
c.execute('CREATE TABLE tags(id INTEGER PRIMARY KEY, name TEXT)')
c.execute('CREATE TABLE note_tags(note INTEGER,tag INTEGER,manual INTEGER)')
c.execute("CREATE TRIGGER tag_cap BEFORE INSERT ON tags WHEN (SELECT count(*) FROM tags)>=30 BEGIN SELECT RAISE(ABORT,'Tag pool full'); END")
for i in range(30):c.execute('INSERT INTO tags VALUES(?,?)',(i+1,str(i)))
c.execute('INSERT INTO note_tags VALUES(1,1,1)')
for sql in re.findall(r'd.execSQL\("([^"\n]+)"\)',s.split('if(a==3&&b>=4)')[1].split('a=4;')[0]):c.execute(sql)
for i in range(30,50):c.execute('INSERT INTO tags VALUES(?,?)',(i+1,str(i)))
try:c.execute("INSERT INTO tags VALUES(51,'overflow')")
except sqlite3.IntegrityError:pass
else:raise AssertionError('capacity')
assert c.execute('SELECT count(*) FROM tags').fetchone()==(50,)
assert c.execute('SELECT * FROM note_tags').fetchone()==(1,1,1)
print('PASS v3 to v4 trigger migration: 30 to 50, manual association preserved, 51 rejected')
assert j.count('if(!permitted.getAsBoolean())throw new CancellationException();')==2
assert '()->allowed(version)' in j and '()->!batchStop&&enabled()&&vault.configured()' in j
assert 'catch(CancellationException e){break;}' in j
assert '待分类笔记已变化，请稍后重试' in j
print('PASS static cancellation guards between AI requests and bounded stale queue')
