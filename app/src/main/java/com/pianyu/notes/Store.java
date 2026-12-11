package com.pianyu.notes;

import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import java.util.*;
import org.json.*;

final class Store extends SQLiteOpenHelper {
    static final class Note {
        long id, created, updated, duration; String original="", body="", transcript="", polished="", audio=""; boolean starred;
        String visible(){ return body; }
    }
    static final class Insight { long id,created; int period; String text=""; }
    static final class Task { long id,created,note,due; String text=""; boolean done; }
    Store(Context c){this(c,"pianyu.db");}
    private final Context appContext;
    final StoreChanges changes;
    Store(Context c,String name){super(c,name,null,7);appContext=c.getApplicationContext();
        changes=new StoreChanges(()->NotionAutoSync.changed(appContext));
    }
    @Override public void onConfigure(SQLiteDatabase db){super.onConfigure(db);try{db.enableWriteAheadLogging();}catch(Exception ignored){}}
    @Override public void onOpen(SQLiteDatabase db){super.onOpen(db);try{db.execSQL("CREATE INDEX IF NOT EXISTS revisions_note ON revisions(note)");db.execSQL("CREATE INDEX IF NOT EXISTS tasks_done_due ON tasks(done,due)");}catch(Exception ignored){}}
    @Override public void onCreate(SQLiteDatabase db){
        db.execSQL("CREATE TABLE notes(id INTEGER PRIMARY KEY AUTOINCREMENT,created INTEGER NOT NULL,updated INTEGER NOT NULL,original TEXT NOT NULL,body TEXT NOT NULL,transcript TEXT NOT NULL,polished TEXT NOT NULL,audio TEXT NOT NULL,duration INTEGER NOT NULL,starred INTEGER NOT NULL DEFAULT 0,deleted INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE INDEX notes_created ON notes(deleted,created DESC)");
        db.execSQL("CREATE TABLE revisions(id INTEGER PRIMARY KEY, note INTEGER NOT NULL,created INTEGER NOT NULL,body TEXT NOT NULL)");
        db.execSQL("CREATE TABLE insights(id INTEGER PRIMARY KEY,created INTEGER NOT NULL,period INTEGER NOT NULL,text TEXT NOT NULL)");
        db.execSQL("CREATE TABLE tasks(id INTEGER PRIMARY KEY,created INTEGER NOT NULL,note INTEGER NOT NULL,text TEXT NOT NULL,done INTEGER NOT NULL DEFAULT 0,due INTEGER NOT NULL DEFAULT 0,notified INTEGER NOT NULL DEFAULT 0)");
        createMemory(db);Knowledge.create(db);createSources(db);
    }
    @Override public void onUpgrade(SQLiteDatabase d,int a,int b){if(a==1){d.execSQL("ALTER TABLE tasks ADD COLUMN due INTEGER NOT NULL DEFAULT 0");d.execSQL("ALTER TABLE tasks ADD COLUMN notified INTEGER NOT NULL DEFAULT 0");createMemory(d);a=2;}if(a==2&&b>=3){Knowledge.create(d);a=3;}if(a==3&&b>=4){d.execSQL("DROP TRIGGER IF EXISTS tag_cap");d.execSQL("CREATE TRIGGER tag_cap BEFORE INSERT ON tags WHEN (SELECT count(*) FROM tags)>=50 BEGIN SELECT RAISE(ABORT,'Tag pool full'); END");a=4;}if(a==4&&b>=5){/* Preserve original note text; formatting belongs in the display layer. */a=5;}if(a==5&&b>=6){d.execSQL("DROP TRIGGER IF EXISTS tag_cap");d.execSQL("CREATE TRIGGER tag_cap BEFORE INSERT ON tags WHEN (SELECT count(*) FROM tags)>=200 BEGIN SELECT RAISE(ABORT,'Tag safety limit'); END");a=6;}if(a==6&&b>=7){
            createSources(d);
            d.execSQL("DELETE FROM tag_excluded WHERE note NOT IN (SELECT id FROM notes)");
            a=7;
        }
        if(a!=b)throw new IllegalStateException("No migration from "+a+" to "+b);}
    private static void createSources(SQLiteDatabase db){
        db.execSQL("CREATE TABLE weread_sources(source TEXT PRIMARY KEY NOT NULL,note INTEGER UNIQUE NOT NULL)");
    }

    Map<String,Long> readingSources(){
        Map<String,Long> rows=new LinkedHashMap<>();
        try(Cursor c=getReadableDatabase().rawQuery("SELECT source,note FROM weread_sources",null)){
            while(c.moveToNext())rows.put(c.getString(0),c.getLong(1));
        }
        return rows;
    }

    // Key and note commit in the same SQLite transaction, even if the process dies mid-book.
    synchronized long importReading(String source,Note note,long book){
        SQLiteDatabase db=getWritableDatabase();
        try(StoreChanges.Write write=changes.begin(db)){
            try(Cursor c=db.rawQuery("SELECT note FROM weread_sources WHERE source=?",new String[]{source})){
                if(c.moveToFirst()){write.success();return c.getLong(0);}
            }
            if(note.id==0)saveNewInBook(note,book);
            else if(get(note.id)==null)throw new IllegalStateException("原笔记不存在");
            db.execSQL("INSERT INTO weread_sources(source,note) VALUES(?,?)",new Object[]{source,note.id});
            write.success();
            return note.id;
        }
    }

    synchronized void notifyNotionChange(){changes.changed();}
    synchronized boolean hasAudio(String name){try(Cursor c=getReadableDatabase().rawQuery("SELECT 1 FROM notes WHERE audio=? LIMIT 1",new String[]{name})){return c.moveToFirst();}}
    synchronized long save(Note n){
        SQLiteDatabase d=getWritableDatabase(); try(StoreChanges.Write write=changes.begin(d)){
            Note old=n.id==0?null:get(n.id);
            // Preserve legacy whitespace in unchanged fields, including when starring a note.
            if(old==null||!Objects.equals(n.body,old.body))n.body=PlainNoteTypography.display(n.body);
            if(old==null||!Objects.equals(n.original,old.original))n.original=PlainNoteTypography.display(n.original);
            if(old==null||!Objects.equals(n.transcript,old.transcript))n.transcript=PlainNoteTypography.display(n.transcript);
            if(old==null||!Objects.equals(n.polished,old.polished))n.polished=PlainNoteTypography.display(n.polished);
            ContentValues v=new ContentValues(); long now=System.currentTimeMillis();
            if(n.id==0){if(n.created<=0)n.created=now;v.put("created",n.created);}
            v.put("updated",now);v.put("original",n.original);v.put("body",n.body);v.put("transcript",n.transcript);v.put("polished",n.polished);v.put("audio",n.audio);v.put("duration",n.duration);v.put("starred",n.starred?1:0);
            if(n.id==0) n.id=d.insertOrThrow("notes",null,v); else {
                if(old!=null&&!old.body.equals(n.body)){ContentValues r=new ContentValues();r.put("note",n.id);r.put("created",now);r.put("body",old.body);d.insertOrThrow("revisions",null,r);}
                if(d.update("notes",v,"id=?",new String[]{""+n.id})!=1)throw new IllegalStateException("笔记不存在");
                if(old!=null&&!old.body.equals(n.body)&&!StabilityRules.meaningful(n.body)){d.delete("note_tags","note=? AND manual=0",new String[]{""+n.id});d.delete("tag_state","note=?",new String[]{""+n.id});}
            } n.updated=now;notifyNotionChange();write.success();return n.id;
        }
    }
    synchronized long saveNewInBook(Note n,long book){if(n.id!=0)throw new IllegalArgumentException("不是新笔记");SQLiteDatabase d=getWritableDatabase();try(StoreChanges.Write write=changes.begin(d)){long id=save(n);d.execSQL("INSERT INTO book_notes(note,book) SELECT ?,id FROM books WHERE id=?",new Object[]{id,book});write.success();return id;}}
    synchronized boolean editBody(long id,String body){Note n=get(id);if(n==null||isTrashed(id))return false;n.body=body;save(n);return true;}
    synchronized void updateCreated(long id,long createdMs){if(id<=0||createdMs<=0)return;ContentValues v=new ContentValues();v.put("created",createdMs);getWritableDatabase().update("notes",v,"id=?",new String[]{""+id});}
    synchronized void toggleStar(long id){Note n=get(id);if(n!=null){n.starred=!n.starred;save(n);}}
    synchronized void setPolished(long id,String result){Note n=get(id);if(n!=null&&!isTrashed(id)){n.polished=result;save(n);}}
    synchronized boolean setPolishedIfCurrent(long id,String expected,String result){Note n=get(id);if(n==null||!StabilityRules.current(expected,n.body,isTrashed(id)))return false;n.polished=result;save(n);return true;}
    synchronized boolean adoptPolished(long id,String body,String suggestion){Note n=get(id);if(n==null||!StabilityRules.current(body,n.body,isTrashed(id))||!suggestion.equals(n.polished)||!StabilityRules.meaningful(suggestion))return false;n.body=suggestion;save(n);return true;}
    synchronized boolean setVoicePolishedIfCurrent(long id,String expectedTranscript,String expectedBody,String result){Note n=get(id);if(n==null||!StabilityRules.current(expectedBody,n.body,isTrashed(id))||!expectedTranscript.equals(n.transcript))return false;n.polished=result;if(expectedBody.equals(expectedTranscript)&&StabilityRules.meaningful(result))n.body=result;save(n);return true;}
    synchronized boolean setTranscriptIfCurrent(long id,String originalBody,String result){
        Note n=get(id);
        if(n==null||isTrashed(id)||!n.transcript.isEmpty()||!StabilityRules.meaningful(result))return false;
        n.transcript=result;
        // A manual edit (including clearing the body) takes priority over a delayed result.
        if(n.body.equals(originalBody)&&!StabilityRules.meaningful(n.body))n.body=result;
        save(n);
        return true;
    }
    boolean sameSources(Map<Long,String> expected){
        if(expected.isEmpty())return true;
        List<Long> ids=new ArrayList<>(expected.keySet());
        for(int start=0;start<ids.size();start+=400){
            List<Long> batch=ids.subList(start,Math.min(ids.size(),start+400));
            String[] args=new String[batch.size()];
            for(int i=0;i<args.length;i++)args[i]=Long.toString(batch.get(i));
            String sql="SELECT id,body FROM notes WHERE deleted=0 AND id IN ("+
                    String.join(",",Collections.nCopies(args.length,"?"))+")";
            try(Cursor c=getReadableDatabase().rawQuery(sql,args)){
                int count=0;
                while(c.moveToNext()){
                    if(!c.getString(1).equals(expected.get(c.getLong(0))))return false;
                    count++;
                }
                if(count!=args.length)return false;
            }
        }
        return true;
    }
    Note get(long id){try(Cursor c=getReadableDatabase().query("notes",null,"id=?",new String[]{""+id},null,null,null)){return c.moveToFirst()?read(c):null;}}
    long noteCount(){
        return android.database.DatabaseUtils.queryNumEntries(getReadableDatabase(),"notes","deleted=0");
    }
    List<Note> notes(long since,String query,boolean stars,boolean trash,int limit){
        return notes(since,query,stars,trash,limit,0,0);
    }
    List<Note> notes(long since,String query,boolean stars,boolean trash,int limit,long book,long tag){
        return findNotes(since,query,stars,trash,limit,book,tag,Collections.emptySet(),false,null);
    }
    private static String contains(String column,boolean literal){
        return literal?"instr("+column+",?)>0":"instr(lower("+column+"),lower(?))>0";
    }
    List<Note> findNotes(long since,String query,boolean stars,boolean trash,int limit,long book,long tag,
                         Set<Long> pins,boolean textOnly,android.os.CancellationSignal signal){
        ArrayList<Note> out=new ArrayList<>();String where="deleted=? AND created>=?";ArrayList<String> args=new ArrayList<>(Arrays.asList(trash?"1":"0",""+since));
        if(book>0){where+=" AND coalesce((SELECT book FROM book_notes WHERE note=notes.id),1)=CAST(? AS INTEGER)";args.add(""+book);}if(tag>0){where+=" AND EXISTS(SELECT 1 FROM note_tags WHERE note=notes.id AND tag=CAST(? AS INTEGER))";args.add(""+tag);}
        if(stars)where+=" AND starred=1";
        for(String term:SearchRanges.terms(query)){
            // Resolve matching tags once per term using note_tags_tag, even for a large notebook.
            boolean literal=term.matches("[\\u3400-\\u9FFF0-9]+");
            where+=" AND ("+contains("body",literal)+" OR "+contains("original",literal)
                    +" OR "+contains("transcript",literal)
                    +" OR notes.id IN (SELECT nt.note FROM tags t CROSS JOIN note_tags nt"
                    +" ON nt.tag=t.id WHERE "+contains("t.name",literal)+"))";
            for(int i=0;i<4;i++)args.add(term);
        }
        String order="created DESC,id DESC";
        if(!pins.isEmpty()){
            // Only parsed positive numeric IDs, never query text. Ranking must precede LIMIT.
            StringJoiner ids=new StringJoiner(",");
            for(Long pin:pins)if(pin!=null&&pin>0)ids.add(Long.toString(pin));
            if(ids.length()>0)order="CASE WHEN id IN ("+ids+") THEN 0 ELSE 1 END,"+order;
        }
        try(Cursor c=getReadableDatabase().query(false,"notes",null,where,args.toArray(new String[0]),
                null,null,order,limit>0&&!textOnly?Integer.toString(limit):null,signal)){
            while(c.moveToNext()){
                if(signal!=null)signal.throwIfCanceled();
                Note n=read(c);
                if(textOnly&&!StabilityRules.meaningful(NoteImages.stripImageLines(n.body)))continue;
                out.add(n);
                if(limit>0&&out.size()>=limit)break;
            }
        }
        return out;
    }
    List<Note> between(long start,long end,int limit){List<Note> out=new ArrayList<>();try(Cursor c=getReadableDatabase().query("notes",null,"deleted=0 AND created>=? AND created<?",new String[]{""+start,""+end},null,null,"created DESC,id DESC",""+limit)){while(c.moveToNext())out.add(read(c));}return out;}
    ReviewStats reviewStats(int period,java.time.Clock clock){return reviewStats(period,clock,Collections.emptySet());}
    ReviewStats reviewStats(int period,java.time.Clock clock,Set<Long> excludeIds){
        boolean filter=excludeIds!=null&&!excludeIds.isEmpty();
        long cutoff=java.time.LocalDate.now(clock).plusDays(1).atStartOfDay(clock.getZone()).toInstant().toEpochMilli();
        long earliest=-1;
        if(!filter){try(Cursor c=getReadableDatabase().rawQuery("SELECT min(created) FROM notes WHERE deleted=0 AND created<?",new String[]{""+cutoff})){if(c.moveToFirst()&&!c.isNull(0))earliest=c.getLong(0);}}
        else{try(Cursor c=getReadableDatabase().rawQuery("SELECT id,created FROM notes WHERE deleted=0 AND created<? ORDER BY created ASC",new String[]{""+cutoff})){while(c.moveToNext()){if(!excludeIds.contains(c.getLong(0))){earliest=c.getLong(1);break;}}}}
        ReviewStats result=new ReviewStats(period,clock,earliest);
        try(Cursor c=getReadableDatabase().rawQuery("SELECT id,created,body FROM notes WHERE deleted=0 AND created>=? AND created<?",new String[]{""+result.start(),""+result.end()})){while(c.moveToNext()){if(filter&&excludeIds.contains(c.getLong(0)))continue;result.add(c.getLong(1),c.getString(2));}}result.finish();return result;
    }
    List<Note> reviewNotes(long start,long end,long tag,boolean favorite,int limit){return reviewNotes(start,end,tag,favorite,limit,Collections.emptySet());}
    List<Note> reviewNotes(long start,long end,long tag,boolean favorite,int limit,Set<Long> excludeIds){
        boolean filter=excludeIds!=null&&!excludeIds.isEmpty();
        String where="deleted=0 AND created>=? AND created<?";List<String> args=new ArrayList<>(Arrays.asList(""+start,""+end));if(tag>0){where+=" AND EXISTS(SELECT 1 FROM note_tags WHERE note=notes.id AND tag=?)";args.add(""+tag);}if(favorite)where+=" AND starred=1";
        List<Note> out=new ArrayList<>();try(Cursor c=getReadableDatabase().query("notes",null,where,args.toArray(new String[0]),null,null,"created DESC,id DESC",(!filter&&limit>0)?""+limit:null)){while(c.moveToNext()){Note n=read(c);if(filter&&excludeIds.contains(n.id))continue;out.add(n);if(limit>0&&out.size()>=limit)break;}}return out;
    }
    private Note read(Cursor c){Note n=new Note();n.id=l(c,"id");n.created=l(c,"created");n.updated=l(c,"updated");n.original=s(c,"original");n.body=s(c,"body");n.transcript=s(c,"transcript");n.polished=s(c,"polished");n.audio=s(c,"audio");n.duration=l(c,"duration");n.starred=l(c,"starred")==1;return n;}
    boolean isTrashed(long id){try(Cursor c=getReadableDatabase().rawQuery("SELECT deleted FROM notes WHERE id=?",new String[]{""+id})){return c.moveToFirst()&&c.getInt(0)==1;}}
    synchronized void trash(long id,boolean value){ContentValues v=new ContentValues();v.put("deleted",value?1:0);getWritableDatabase().update("notes",v,"id=?",new String[]{""+id});notifyNotionChange();}
    List<String> revisions(long id){ArrayList<String> a=new ArrayList<>();try(Cursor c=getReadableDatabase().rawQuery("SELECT body FROM revisions WHERE note=? ORDER BY id DESC",new String[]{""+id})){while(c.moveToNext())a.add(c.getString(0));}return a;}
    long insight(int period,String text){ContentValues v=new ContentValues();v.put("created",System.currentTimeMillis());v.put("period",period);v.put("text",text);return getWritableDatabase().insertOrThrow("insights",null,v);}
    Insight latest(int period){try(Cursor c=getReadableDatabase().query("insights",null,"period=?",new String[]{""+period},null,null,"id DESC","1")){if(!c.moveToFirst())return null;Insight x=new Insight();x.id=l(c,"id");x.created=l(c,"created");x.period=(int)l(c,"period");x.text=s(c,"text");return x;}}
    private Insight readInsight(Cursor c){Insight x=new Insight();x.id=l(c,"id");x.created=l(c,"created");x.period=(int)l(c,"period");x.text=s(c,"text");return x;}
    Insight insightById(long id){try(Cursor c=getReadableDatabase().query("insights",null,"id=?",new String[]{""+id},null,null,null,"1")){return c.moveToFirst()?readInsight(c):null;}}
    Insight latestAutomatic(int period){try(Cursor c=getReadableDatabase().query("insights",null,"period=? AND text LIKE '周期回顾 · %'",new String[]{""+period},null,null,"id DESC","1")){return c.moveToFirst()?readInsight(c):null;}}
    long countAfter(long time){return android.database.DatabaseUtils.longForQuery(getReadableDatabase(),"SELECT count(*) FROM notes WHERE deleted=0 AND created>?",new String[]{""+time});}
    List<Insight> insights(int limit){return insights(0,limit);}
    List<Insight> insights(int filter,int limit){String where=switch(filter){case 1->"text NOT LIKE '周期回顾 · %'";case 2->"period=0 AND text LIKE '周期回顾 · %'";case 3->"period=1 AND text LIKE '周期回顾 · %'";default->null;};ArrayList<Insight> out=new ArrayList<>();try(Cursor c=getReadableDatabase().query("insights",null,where,null,null,null,"id DESC",""+limit)){while(c.moveToNext())out.add(readInsight(c));}return out;}
    List<Insight> insights(){ArrayList<Insight> a=new ArrayList<>();try(Cursor c=getReadableDatabase().query("insights",null,null,null,null,null,"id DESC")){while(c.moveToNext()){Insight x=new Insight();x.id=l(c,"id");x.created=l(c,"created");x.period=(int)l(c,"period");x.text=s(c,"text");a.add(x);}}return a;}
    synchronized void task(long note,String text){String t=text.trim();if(!StabilityRules.meaningful(t)||(note!=0&&(get(note)==null||isTrashed(note))))return;try(Cursor c=getReadableDatabase().rawQuery("SELECT id FROM tasks WHERE note=? AND text=?",new String[]{""+note,t})){if(c.moveToFirst())return;}ContentValues v=new ContentValues();v.put("created",System.currentTimeMillis());v.put("note",note);v.put("text",t);getWritableDatabase().insertOrThrow("tasks",null,v);}
    List<Task> tasks(){ArrayList<Task> a=new ArrayList<>();try(Cursor c=getReadableDatabase().query("tasks",null,null,null,null,null,"done ASC,id DESC")){while(c.moveToNext()){Task t=new Task();t.id=l(c,"id");t.note=l(c,"note");t.created=l(c,"created");t.text=s(c,"text");t.done=l(c,"done")==1;t.due=l(c,"due");a.add(t);}}return a;}
    void done(long id,boolean done){ContentValues v=new ContentValues();v.put("done",done?1:0);if(!done)v.put("notified",0);getWritableDatabase().update("tasks",v,"id=?",new String[]{""+id});}
    private static void createMemory(SQLiteDatabase db){db.execSQL("CREATE TABLE memory(key TEXT PRIMARY KEY,value TEXT NOT NULL,touched INTEGER NOT NULL)");}
    synchronized String memory(String key){try(Cursor c=getReadableDatabase().rawQuery("SELECT value FROM memory WHERE key=?",new String[]{key})){return c.moveToFirst()?c.getString(0):null;}}
    synchronized void memory(String key,String value){ContentValues v=new ContentValues();v.put("key",key);v.put("value",value);v.put("touched",System.currentTimeMillis());SQLiteDatabase db=getWritableDatabase();db.insertWithOnConflict("memory",null,v,SQLiteDatabase.CONFLICT_REPLACE);db.execSQL("DELETE FROM memory WHERE key IN (SELECT key FROM memory ORDER BY touched DESC LIMIT -1 OFFSET 600)");}
    synchronized void clearMemory(){getWritableDatabase().delete("memory",null,null);}
    void due(long id,long time){ContentValues v=new ContentValues();v.put("due",time);v.put("notified",0);getWritableDatabase().update("tasks",v,"id=?",new String[]{""+id});}
    List<Task> dueTasks(long now){ArrayList<Task> out=new ArrayList<>();try(Cursor c=getReadableDatabase().rawQuery("SELECT * FROM tasks WHERE done=0 AND notified=0 AND due>0 AND due<=? ORDER BY due LIMIT 30",new String[]{""+now})){while(c.moveToNext()){Task t=new Task();t.id=l(c,"id");t.due=l(c,"due");t.text=s(c,"text");out.add(t);}}return out;}
    void releaseReminder(long id,long due){ContentValues v=new ContentValues();v.put("notified",0);getWritableDatabase().update("tasks",v,"id=? AND due=? AND done=0",new String[]{""+id,""+due});}
    boolean claimReminder(long id,long due){ContentValues v=new ContentValues();v.put("notified",1);return getWritableDatabase().update("tasks",v,"id=? AND due=? AND done=0 AND notified=0",new String[]{""+id,""+due})==1;}
    synchronized void deleteInsight(long id){getWritableDatabase().delete("insights","id=?",new String[]{""+id});}
    synchronized void updateTask(long id,String text){String t=text==null?"":text.trim();if(!StabilityRules.meaningful(t))return;ContentValues v=new ContentValues();v.put("text",t);getWritableDatabase().update("tasks",v,"id=?",new String[]{""+id});}
    synchronized void deleteTask(long id){getWritableDatabase().delete("tasks","id=?",new String[]{""+id});}
    synchronized void purge(long id,java.io.File filesDir){
        purgeSelected(Collections.singletonList(id),filesDir);
    }
    List<Long> trashSnapshot(){return TrashCleaner.snapshot(getReadableDatabase());}
    synchronized int purgeTrash(java.io.File filesDir){return purgeSelected(trashSnapshot(),filesDir);}
    synchronized int purgeSelected(List<Long> ids,java.io.File filesDir){
        return new TrashCleaner().purge(getWritableDatabase(),
                appContext.getSharedPreferences("draft",Context.MODE_PRIVATE),filesDir,ids);
    }
    static long l(Cursor c,String k){return c.getLong(c.getColumnIndexOrThrow(k));}static String s(Cursor c,String k){return c.getString(c.getColumnIndexOrThrow(k));}
}
