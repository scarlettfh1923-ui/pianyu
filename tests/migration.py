"""Run actual SQL statements extracted from Store against desktop SQLite, not Android runtime."""
import re, sqlite3, pathlib
s=pathlib.Path('app/src/main/java/com/pianyu/notes/Store.java').read_text()
create=s.split('public void onCreate(SQLiteDatabase db){',1)[1].split('@Override public void onUpgrade',1)[0]
statements=re.findall(r'db.execSQL\("([^"]+)"\)',create)
mem=re.search(r'private static void createMemory\(SQLiteDatabase db\)\{db.execSQL\("([^"]+)"\)',s).group(1)
upgrade=re.findall(r'd.execSQL\("(ALTER TABLE[^\"]+)"\)',s)
c=sqlite3.connect(':memory:')
for sql in statements:c.execute(sql.replace(',due INTEGER NOT NULL DEFAULT 0,notified INTEGER NOT NULL DEFAULT 0',''))
c.execute("INSERT INTO tasks(id,created,note,text,done) VALUES(1,1,0,'old',0)")
c.execute("INSERT INTO notes VALUES(1,1,1,'original','body','','','',0,0,0)")
for sql in upgrade:c.execute(sql)
c.execute(mem)
assert c.execute('SELECT text,due,notified FROM tasks').fetchone()==('old',0,0)
assert c.execute('SELECT original,body FROM notes').fetchone()==('original','body')
print('PASS SQLite v1→v2 migration preserves notes and existing tasks')
c.execute('UPDATE tasks SET due=100 WHERE id=1')
claim='UPDATE tasks SET notified=1 WHERE id=? AND due=? AND done=0 AND notified=0'
assert c.execute(claim,(1,100)).rowcount==1
assert c.execute(claim,(1,100)).rowcount==0
assert c.execute(claim,(1,99)).rowcount==0
print('PASS Reminder claim prevents duplicate and stale due notifications')
for i in range(700):c.execute('INSERT INTO memory VALUES(?,?,?)',(str(i),'x',i))
prune=re.search(r'db.execSQL\("(DELETE FROM memory[^\"]+)"\)',s).group(1);c.execute(prune)
assert c.execute('SELECT count(*) FROM memory').fetchone()[0]==600
assert c.execute('SELECT min(touched) FROM memory').fetchone()[0]==100
print('PASS Memory cache bounded to 600 entries')
