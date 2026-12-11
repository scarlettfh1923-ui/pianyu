package com.pianyu.notes;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import org.json.*;

/** Controlled local taxonomy: 28 orthogonal foundation tags + 10 evidence-promoted growth tags (total <= 38). */
final class Knowledge {
    static final int FOUNDATION_CAP=28, CAP=10, TOTAL_CAP=FOUNDATION_CAP+CAP, CANDIDATE_THRESHOLD=5, STEP=100;
    static final long DEFAULT_BOOK=1;
    /** Four balanced groups, 28 orthogonal foundation tags. Foundations do not consume AI growth slots. */
    static final String[][] FOUNDATIONS={
        {"日常与自我","日常","情绪","自我成长","健康","运动","习惯","旅行"},
        {"关系与情感","爱情","婚姻","家庭","亲情","友情","社交","性别"},
        {"阅读与文艺","阅读","文学","电影","音乐","写作","哲学","历史"},
        {"社会与现实","工作","学习","科技","经济","财务","社会","法律"}
    };
    /** Non-destructive in-place renames from legacy foundation labels so existing note_tags IDs stay intact. */
    static final String[][] FOUNDATION_MIGRATION={
        {"日常生活","日常"},{"生活片段","日常"},{"生活习惯","习惯"},{"健康运动","健康"},
        {"旅行见闻","旅行"},{"家庭生活","家庭"},{"情绪感受","情绪"},
        {"亲密关系","爱情"},{"人际交往","社交"},{"人际关系","社交"},{"性别议题","性别"},
        {"人生抉择","自我成长"},{"人生选择","自我成长"},
        {"文学作品","文学"},{"影视艺术","电影"},{"音乐审美","音乐"},
        {"历史研究","历史"},{"哲学思想","哲学"},{"人工智能","科技"},
        {"读书札记","阅读"},{"职场观察","工作"},{"社会观察","社会"},{"教育","学习"}
    };
    private static final String[] BLOCKED_SUFFIXES={
        "旅游","旅行","游记","出游","自驾","攻略","打卡","读后感","观后感","日记","周记","月记","总结","计划","清单","省","市","县","区","国"
    };
    private static final Set<String> GENERIC_TAGS=new HashSet<>(Arrays.asList(
        "生活","思考","问题","其他","杂项","随记","记录","笔记","感想","备忘","观点","想法","事情","内容","个人","经验"
    ));

    static boolean foundation(String name){for(String[] group:FOUNDATIONS)for(int i=1;i<group.length;i++)if(group[i].equals(name))return true;return false;}
    static String group(String name){for(String[] group:FOUNDATIONS)for(int i=1;i<group.length;i++)if(group[i].equals(name))return group[0];return "成长标签";}

    /** Strict anti-fragmentation validator for AI-proposed candidate themes. */
    static boolean validCandidateName(String raw){
        if(raw==null)return false;
        String n;try{n=tagName(raw);}catch(Exception e){return false;}
        if(n.codePointCount(0,n.length())<2||n.codePointCount(0,n.length())>4)return false;
        if(genericTag(n)||foundation(n))return false;
        if(n.matches(".*[0-9０-９\\p{Punct}].*"))return false;
        for(String suffix:BLOCKED_SUFFIXES)if(n.endsWith(suffix))return false;
        return true;
    }

    /** Never evict an existing tag, including legacy or manually curated tags. */
    synchronized int seedFoundations(){synchronized(store){SQLiteDatabase d=db();int added=0;try(StoreChanges.Write write=store.changes.begin(d)){
        HashSet<String> names=new HashSet<>();for(Entry e:tags())names.add(normalizedTag(e.name));
        for(String[] pair:FOUNDATION_MIGRATION){
            if(!names.contains(normalizedTag(pair[0]))||names.contains(normalizedTag(pair[1])))continue;
            ContentValues rename=new ContentValues();rename.put("name",pair[1]);
            int affected=d.update("tags",rename,"name=? AND locked=1",new String[]{pair[0]});
            if(affected==1){names.remove(normalizedTag(pair[0]));names.add(normalizedTag(pair[1]));added++;}
        }
        List<Entry> current=tags();
        int remaining=Math.max(0,200-current.size()); // same physical limit as tag_cap
        HashSet<String> existing=new HashSet<>();for(Entry e:current)existing.add(normalizedTag(e.name));
        for(String[] group:FOUNDATIONS)for(int i=1;i<group.length;i++){
            String n=group[i];
            if(remaining==0||existing.contains(normalizedTag(n)))continue;
            remaining--;
            ContentValues v=new ContentValues();v.put("name",n);v.put("manual",0);v.put("locked",1);v.put("color",Math.floorMod(n.hashCode(),4));d.insertOrThrow("tags",null,v);existing.add(normalizedTag(n));added++;
        }
        if(added>0)changed();write.success();return added;
    }}}

    int dynamicCount(){int n=0;for(Entry e:tags())if(!foundation(e.name)&&!e.locked&&!e.manual)n++;return n;}
    int foundationCount(){int n=0;for(Entry e:tags())if(foundation(e.name))n++;return n;}

    /** Resolve a previously merged alias name back to its canonical target tag ID if present. */
    private long resolveAlias(String raw){
        String norm=normalizedTag(raw);
        try(Cursor c=db().rawQuery("SELECT new_tag,name FROM tag_alias ORDER BY id DESC",null)){
            while(c.moveToNext()){
                if(normalizedTag(c.getString(1)).equals(norm)){
                    long target=c.getLong(0);
                    if(find(target)!=null)return target;
                }
            }
        }
        return 0;
    }

    /** Record candidate evidence across distinct notes; auto-promote once >= CANDIDATE_THRESHOLD (5) distinct notes agree. */
    private long recordCandidateAndMaybePromote(SQLiteDatabase d,String raw,long noteId){
        if(!validCandidateName(raw))return 0;
        String n=tagName(raw);
        String norm=normalizedTag(n);
        // Check existing tags & aliases first.
        for(Entry e:tags())if(normalizedTag(e.name).equals(norm))return e.id;
        long aliased=resolveAlias(n);
        if(aliased>0)return aliased;

        String seenKey="candidate_seen:"+norm+":"+noteId;
        try(Cursor c=d.rawQuery("SELECT 1 FROM tag_meta WHERE key=?",new String[]{seenKey})){
            if(!c.moveToFirst())d.execSQL("INSERT OR REPLACE INTO tag_meta(key,value) VALUES(?,?)",new Object[]{seenKey,"1"});
        }
        ArrayList<Long> supportingNotes=new ArrayList<>();
        try(Cursor c=d.rawQuery("SELECT key FROM tag_meta WHERE key LIKE ?",new String[]{"candidate_seen:"+norm+":%"})){
            while(c.moveToNext()){
                String k=c.getString(0);
                int idx=k.lastIndexOf(':');
                if(idx>0)try{long nid=Long.parseLong(k.substring(idx+1));if(store.get(nid)!=null&&!store.isTrashed(nid))supportingNotes.add(nid);}catch(Exception ignored){}
            }
        }
        String key="candidate:"+norm;
        d.execSQL("INSERT OR REPLACE INTO tag_meta(key,value) VALUES(?,?)",new Object[]{key,supportingNotes.size()+"|"+noteId+"|"+n});

        // Auto-promote once >= 5 distinct notes support this reusable theme and growth budget allows.
        if(supportingNotes.size()>=CANDIDATE_THRESHOLD&&dynamicCount()<CAP){
            long newTagId=insertTag(n,false);
            for(long nid:supportingNotes){
                // Backfill supporting notes respecting user exclusions and 3-tag ceiling.
                int currentCount=0;
                try(Cursor cnt=d.rawQuery("SELECT count(*) FROM note_tags WHERE note=?",new String[]{""+nid})){if(cnt.moveToFirst())currentCount=cnt.getInt(0);}
                if(currentCount<3){
                    d.execSQL("INSERT OR IGNORE INTO note_tags(note,tag,manual) SELECT ?,?,0 WHERE NOT EXISTS(SELECT 1 FROM tag_excluded WHERE note=? AND tag=?)",new Object[]{nid,newTagId,nid,newTagId});
                }
            }
            d.delete("tag_meta","key=? OR key LIKE ?",new String[]{key,"candidate_seen:"+norm+":%"});
            changed();
            return newTagId;
        }
        return 0;
    }

    synchronized void suggest(String raw,long note){synchronized(store){SQLiteDatabase d=db();try(StoreChanges.Write write=store.changes.begin(d)){recordCandidateAndMaybePromote(d,raw,note);write.success();}}}

    synchronized List<String> candidates(){
        ArrayList<String> out=new ArrayList<>();
        try(Cursor c=db().rawQuery("SELECT value FROM tag_meta WHERE key LIKE 'candidate:%' ORDER BY key",null)){
            while(c.moveToNext()){
                String[] p=c.getString(0).split("\\|",3);
                if(p.length==3){try{long cnt=Long.parseLong(p[0]);if(cnt>=2)out.add(p[2]+"（"+cnt+"/"+CANDIDATE_THRESHOLD+"）");}catch(Exception ignored){}}
            }
        }
        return out;
    }

    final Store store;
    Knowledge(Store store){this.store=store;}
    static void create(SQLiteDatabase db){
        db.execSQL("CREATE TABLE books(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT NOT NULL UNIQUE,color INTEGER NOT NULL DEFAULT 0,position INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("INSERT INTO books(id,name,color) VALUES(1,'随记',0)");
        db.execSQL("CREATE TABLE book_notes(note INTEGER PRIMARY KEY,book INTEGER NOT NULL REFERENCES books(id))");
        db.execSQL("CREATE INDEX book_notes_book ON book_notes(book,note)");
        db.execSQL("CREATE TABLE tags(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT NOT NULL UNIQUE,manual INTEGER NOT NULL DEFAULT 0,locked INTEGER NOT NULL DEFAULT 0,color INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE TABLE note_tags(note INTEGER NOT NULL,tag INTEGER NOT NULL,manual INTEGER NOT NULL DEFAULT 0,PRIMARY KEY(note,tag))");
        db.execSQL("CREATE INDEX note_tags_tag ON note_tags(tag,note)");
        db.execSQL("CREATE TABLE tag_excluded(note INTEGER NOT NULL,tag INTEGER NOT NULL,PRIMARY KEY(note,tag))");
        db.execSQL("CREATE TABLE tag_state(note INTEGER PRIMARY KEY,summary TEXT NOT NULL,done INTEGER NOT NULL DEFAULT 1)");
        db.execSQL("CREATE TRIGGER tag_dirty AFTER UPDATE OF body ON notes WHEN OLD.body<>NEW.body BEGIN UPDATE tag_state SET done=0 WHERE note=NEW.id; END");
        db.execSQL("CREATE TABLE tag_meta(key TEXT PRIMARY KEY,value TEXT NOT NULL)");
        db.execSQL("CREATE TABLE tag_history(id INTEGER PRIMARY KEY AUTOINCREMENT,created INTEGER NOT NULL,snapshot TEXT NOT NULL,description TEXT NOT NULL)");
        db.execSQL("CREATE TABLE tag_alias(id INTEGER PRIMARY KEY AUTOINCREMENT,old_tag INTEGER NOT NULL,new_tag INTEGER NOT NULL,name TEXT NOT NULL)");
        db.execSQL("CREATE TRIGGER tag_cap BEFORE INSERT ON tags WHEN (SELECT count(*) FROM tags)>=200 BEGIN SELECT RAISE(ABORT,'Tag safety limit'); END");
    }
    static final class Entry {long id;String name;int color,count;boolean manual,locked;Entry(long id,String name,int color,int count,boolean manual,boolean locked){this.id=id;this.name=name;this.color=color;this.count=count;this.manual=manual;this.locked=locked;}}
    private SQLiteDatabase db(){return store.getWritableDatabase();}
    static String tagName(String raw){String n=name(raw);if(n.codePointCount(0,n.length())>4)throw new IllegalArgumentException("标签最多4个字");return n;}
    static String name(String raw){String n=raw.trim().replaceFirst("^#+\\s*", "");if(!StabilityRules.meaningful(n)||n.codePointCount(0,n.length())>24||n.matches("(?s).*\\p{Cntrl}.*"))throw new IllegalArgumentException("名称需为1至24个字符");return n;}
    private List<Entry> entries(String sql,String...args){List<Entry> out=new ArrayList<>();try(Cursor c=db().rawQuery(sql,args)){while(c.moveToNext())out.add(new Entry(c.getLong(0),c.getString(1),c.getInt(2),c.getInt(3),c.getInt(4)!=0,c.getInt(5)!=0));}return out;}
    List<Entry> books(){return entries("SELECT b.id,b.name,b.color,(SELECT count(*) FROM notes n LEFT JOIN book_notes bn ON bn.note=n.id WHERE n.deleted=0 AND coalesce(bn.book,1)=b.id),1,1 FROM books b ORDER BY b.position,b.id");}
    List<Entry> tags(){return entries("SELECT t.id,t.name,t.color,(SELECT count(*) FROM note_tags nt JOIN notes n ON n.id=nt.note WHERE nt.tag=t.id AND n.deleted=0),t.manual,t.locked FROM tags t ORDER BY t.manual DESC,t.id");}
    List<Entry> reviewTags(long start,long end){return entries("SELECT t.id,t.name,t.color,count(*),t.manual,t.locked FROM tags t JOIN note_tags nt ON nt.tag=t.id JOIN notes n ON n.id=nt.note WHERE n.deleted=0 AND n.created>=? AND n.created<? GROUP BY t.id ORDER BY count(*) DESC,t.id", ""+start,""+end);}
    List<Entry> reviewTags(long start,long end,Set<Long> excludeIds){
        if(excludeIds==null||excludeIds.isEmpty())return reviewTags(start,end);
        Map<Long,Entry> meta=new LinkedHashMap<>();Map<Long,Integer> counts=new HashMap<>();
        try(Cursor c=db().rawQuery("SELECT nt.note,t.id,t.name,t.color,t.manual,t.locked FROM tags t JOIN note_tags nt ON nt.tag=t.id JOIN notes n ON n.id=nt.note WHERE n.deleted=0 AND n.created>=? AND n.created<?",new String[]{""+start,""+end})){
            while(c.moveToNext()){
                if(excludeIds.contains(c.getLong(0)))continue;
                long tid=c.getLong(1);
                counts.put(tid,counts.getOrDefault(tid,0)+1);
                if(!meta.containsKey(tid))meta.put(tid,new Entry(tid,c.getString(2),c.getInt(3),0,c.getInt(4)==1,c.getInt(5)==1));
            }
        }
        List<Entry> out=new ArrayList<>();
        for(Map.Entry<Long,Entry> e:meta.entrySet()){Entry base=e.getValue();out.add(new Entry(base.id,base.name,base.color,counts.getOrDefault(base.id,0),base.manual,base.locked));}
        out.sort((a,b)->{int cmp=Integer.compare(b.count,a.count);return cmp!=0?cmp:Long.compare(a.id,b.id);});
        return out;
    }
    static final class CardInfo {
        final Entry book;
        final List<Entry> tags=new ArrayList<>();
        CardInfo(Entry book){this.book=book;}
    }

    // Preserve the order and flags of tags(note). Split large lists below SQLite's bind limit.
    Map<Long,CardInfo> loadPage(List<Store.Note> notes){return loadPage(notes,false);}

    // Recheck live notebook membership immediately before each sync, even after slow network calls.
    CardInfo liveCard(Store.Note note){
        return loadPage(Collections.singletonList(note),true).get(note.id);
    }
    private Map<Long,CardInfo> loadPage(List<Store.Note> notes,boolean liveOnly){
        Map<Long,CardInfo> page=new HashMap<>();
        for(int start=0;start<notes.size();start+=400){
            String[] ids=new String[Math.min(400,notes.size()-start)];
            for(int i=0;i<ids.length;i++)ids[i]=Long.toString(notes.get(start+i).id);
            String sql="SELECT n.id,b.id,b.name,b.color,t.id,t.name,t.color,t.manual,t.locked"
                    +" FROM notes n LEFT JOIN book_notes bn ON bn.note=n.id"
                    +" LEFT JOIN books b ON b.id=coalesce(bn.book,1)"
                    +" LEFT JOIN note_tags nt ON nt.note=n.id LEFT JOIN tags t ON t.id=nt.tag"
                    +" WHERE n.id IN ("+String.join(",",Collections.nCopies(ids.length,"?"))+")"
                    +(liveOnly?" AND n.deleted=0":"")
                    +" ORDER BY n.id,nt.manual DESC,t.id";
            try(Cursor c=db().rawQuery(sql,ids)){
                long last=0;
                CardInfo info=null;
                while(c.moveToNext()){
                    long id=c.getLong(0);
                    if(info==null||id!=last){
                        Entry book=c.isNull(1)?new Entry(DEFAULT_BOOK,"随记",0,0,true,true)
                                :new Entry(c.getLong(1),c.getString(2),c.getInt(3),0,true,true);
                        info=new CardInfo(book);
                        page.put(id,info);
                        last=id;
                    }
                    if(!c.isNull(4))info.tags.add(new Entry(c.getLong(4),c.getString(5),c.getInt(6),
                            0,c.getInt(7)!=0,c.getInt(8)!=0));
                }
            }
        }
        return page;
    }
    List<Entry> tags(long note){return entries("SELECT t.id,t.name,t.color,0,t.manual,t.locked FROM tags t JOIN note_tags nt ON nt.tag=t.id WHERE nt.note=? ORDER BY nt.manual DESC,t.id", ""+note);}
    Entry book(long note){List<Entry> a=entries("SELECT b.id,b.name,b.color,0,1,1 FROM books b WHERE b.id=coalesce((SELECT book FROM book_notes WHERE note=?),1)",""+note);return a.isEmpty()?new Entry(1,"随记",0,0,true,true):a.get(0);}
    long epoch(){return number("epoch");} private long number(String key){try(Cursor c=db().rawQuery("SELECT value FROM tag_meta WHERE key=?",new String[]{key})){return c.moveToFirst()?Long.parseLong(c.getString(0)):0;}}
    private void number(String key,long n){db().execSQL("INSERT OR REPLACE INTO tag_meta(key,value) VALUES(?,?)",new Object[]{key,""+n});}
    private void changed(){number("epoch",epoch()+1);store.notifyNotionChange();}
    synchronized long addBook(String text){synchronized(store){ContentValues v=new ContentValues();String n=name(text);v.put("name",n);v.put("color",Math.floorMod(n.hashCode(),4));try(Cursor c=db().rawQuery("SELECT coalesce(max(position),0)+1 FROM books",null)){c.moveToFirst();v.put("position",c.getLong(0));}return db().insertOrThrow("books",null,v);}}
    synchronized void renameBook(long id,String text){synchronized(store){if(id==1)throw new IllegalArgumentException("默认笔记本不可改名");db().execSQL("UPDATE books SET name=? WHERE id=?",new Object[]{name(text),id});}}
    synchronized void bookColor(long id,int color){synchronized(store){db().execSQL("UPDATE books SET color=? WHERE id=?",new Object[]{Math.floorMod(color,4),id});}}
    synchronized void bookUp(long id){synchronized(store){SQLiteDatabase d=db();List<Entry> a=books();int i=0;while(i<a.size()&&a.get(i).id!=id)i++;if(i<=1||i>=a.size())return;Collections.swap(a,i,i-1);try(StoreChanges.Write write=store.changes.begin(d)){for(int j=0;j<a.size();j++)d.execSQL("UPDATE books SET position=? WHERE id=?",new Object[]{j,a.get(j).id});write.success();}}}
    synchronized void move(long note,long book){synchronized(store){SQLiteDatabase d=db();d.execSQL("INSERT OR REPLACE INTO book_notes(note,book) SELECT ?,id FROM books WHERE id=? AND EXISTS(SELECT 1 FROM notes WHERE id=?)",new Object[]{note,book,note});store.notifyNotionChange();}}
    synchronized void removeBook(long id){synchronized(store){if(id==1)return;SQLiteDatabase d=db();try(StoreChanges.Write write=store.changes.begin(d)){d.delete("book_notes","book=?",new String[]{""+id});d.delete("books","id=?",new String[]{""+id});write.success();}}}
    private long insertTag(String text,boolean manual){String n=tagName(text);ContentValues v=new ContentValues();v.put("name",n);v.put("manual",manual?1:0);v.put("locked",manual?1:0);v.put("color",Math.floorMod(n.hashCode(),4));return db().insertOrThrow("tags",null,v);}
    synchronized long addManual(String text){synchronized(store){long id=insertTag(text,true);changed();return id;}}
    synchronized void renameTag(long id,String text){synchronized(store){if(find(id)!=null&&foundation(find(id).name))throw new IllegalArgumentException("基础标签不可改名");db().execSQL("UPDATE tags SET name=?,locked=1 WHERE id=?",new Object[]{tagName(text),id});changed();}}
    synchronized void lock(long id,boolean value){synchronized(store){db().execSQL("UPDATE tags SET locked=? WHERE id=? AND manual=0",new Object[]{value?1:0,id});changed();}}
    synchronized void attach(long note,long tag,boolean value){synchronized(store){SQLiteDatabase d=db();try(StoreChanges.Write write=store.changes.begin(d)){if(store.get(note)==null||find(tag)==null)return;if(value){d.delete("tag_excluded","note=? AND tag=?",new String[]{""+note,""+tag});d.execSQL("INSERT OR REPLACE INTO note_tags(note,tag,manual) SELECT ?,id,1 FROM tags WHERE id=? AND EXISTS(SELECT 1 FROM notes WHERE id=?)",new Object[]{note,tag,note});}else{d.delete("note_tags","note=? AND tag=?",new String[]{""+note,""+tag});d.execSQL("INSERT OR IGNORE INTO tag_excluded(note,tag) VALUES(?,?)",new Object[]{note,tag});}changed();write.success();}}}
    synchronized void mergeManual(long from,long to){synchronized(store){SQLiteDatabase d=db();try(StoreChanges.Write write=store.changes.begin(d)){Entry a=find(from),b=find(to);if(a==null||b==null||from==to||foundation(a.name))throw new IllegalArgumentException("无效标签或基础标签不可合并");
        d.execSQL("INSERT OR IGNORE INTO note_tags(note,tag,manual) SELECT note,?,manual FROM note_tags WHERE tag=? AND note NOT IN(SELECT note FROM tag_excluded WHERE tag=?)",new Object[]{to,from,to});
        d.execSQL("UPDATE note_tags SET manual=1 WHERE tag=? AND note IN(SELECT note FROM note_tags WHERE tag=? AND manual=1)",new Object[]{to,from});
        d.execSQL("INSERT INTO tag_alias(old_tag,new_tag,name) VALUES(?,?,?)",new Object[]{from,to,a.name});
        d.delete("note_tags","tag=?",new String[]{""+from});d.delete("tag_excluded","tag=?",new String[]{""+from});d.delete("tags","id=?",new String[]{""+from});d.execSQL("UPDATE tags SET locked=1 WHERE id=?",new Object[]{to});changed();write.success();}}}
    private static String normalizedTag(String s){return java.text.Normalizer.normalize(s,java.text.Normalizer.Form.NFKC).toLowerCase(java.util.Locale.ROOT).replaceAll("[\\s\\p{Z}]+","");}
    private static boolean genericTag(String s){return GENERIC_TAGS.contains(normalizedTag(s));}
    synchronized void removeTag(long id){synchronized(store){if(find(id)!=null&&foundation(find(id).name))throw new IllegalArgumentException("基础标签不可删除");SQLiteDatabase d=db();try(StoreChanges.Write write=store.changes.begin(d)){d.delete("note_tags","tag=?",new String[]{""+id});d.delete("tag_excluded","tag=?",new String[]{""+id});d.delete("tags","id=?",new String[]{""+id});changed();write.success();}}}
    List<Long> untagged(){ArrayList<Long> out=new ArrayList<>();try(Cursor c=db().rawQuery("SELECT n.id FROM notes n WHERE n.deleted=0 AND NOT EXISTS(SELECT 1 FROM note_tags t WHERE t.note=n.id) ORDER BY n.id DESC",null)){while(c.moveToNext()){long id=c.getLong(0);Store.Note n=store.get(id);if(n!=null&&StabilityRules.meaningful(n.body))out.add(id);}}return out;}
    synchronized void queueAll(){synchronized(store){db().execSQL("UPDATE tag_state SET done=0");}}
    synchronized void queueUntagged(){synchronized(store){db().execSQL("DELETE FROM tag_state WHERE note IN (SELECT n.id FROM notes n WHERE n.deleted=0 AND NOT EXISTS(SELECT 1 FROM note_tags t WHERE t.note=n.id))");}}
    List<Long> pending(){return pendingBatch(1);}
    List<Long> pendingBatch(int limit){
        ArrayList<Long> out=new ArrayList<>();
        try(Cursor c=db().rawQuery("SELECT n.id FROM notes n LEFT JOIN tag_state s ON s.note=n.id WHERE n.deleted=0 AND length(trim(n.body,char(9,10,11,12,13,28,29,30,31,32,160,5760,8192,8193,8194,8195,8196,8197,8198,8199,8200,8201,8202,8232,8233,8239,8287,12288)))>0 AND (s.note IS NULL OR s.done=0) ORDER BY n.id DESC LIMIT ?",new String[]{""+Math.max(1,limit)})){
            while(c.moveToNext())out.add(c.getLong(0));
        }
        return out;
    }
    int pendingCount(){
        try(Cursor c=db().rawQuery("SELECT count(*) FROM notes n LEFT JOIN tag_state s ON s.note=n.id WHERE n.deleted=0 AND length(trim(n.body,char(9,10,11,12,13,28,29,30,31,32,160,5760,8192,8193,8194,8195,8196,8197,8198,8199,8200,8201,8202,8232,8233,8239,8287,12288)))>0 AND (s.note IS NULL OR s.done=0)",null)){
            return c.moveToFirst()?c.getInt(0):0;
        }
    }
    int aiCount(){int n=0;for(Entry e:tags())if(!e.manual)n++;return n;}
    int budget(){return CAP;}
    long processed(){try(Cursor c=db().rawQuery("SELECT count(*) FROM tag_state WHERE done=1",null)){c.moveToFirst();return c.getLong(0);}}
    boolean due(){return processed()>=number("optimized")+STEP;}
    private Entry find(long id){for(Entry e:tags())if(e.id==id)return e;return null;}
    private boolean protectedTag(Entry e){if(e==null||e.manual||e.locked||foundation(e.name))return true;try(Cursor c=db().rawQuery("SELECT 1 FROM note_tags WHERE tag=? AND manual=1 UNION SELECT 1 FROM tag_excluded WHERE tag=? LIMIT 1",new String[]{""+e.id,""+e.id})){return c.moveToFirst();}}

    /** Apply a single note's classification result. Never creates a one-off tag directly; routes proposals through candidate evidence pool. */
    synchronized boolean apply(long note,String body,long expected,JSONObject result)throws Exception{synchronized(store){
        SQLiteDatabase d=db();try(StoreChanges.Write write=store.changes.begin(d)){
            Store.Note n=store.get(note);
            if(n==null||store.isTrashed(note)||!StabilityRules.meaningful(n.body)||!n.body.equals(body)||expected!=epoch())return false;
            JSONArray ids=result.optJSONArray("ids");
            if(ids==null)ids=new JSONArray();
            LinkedHashSet<Long> selected=new LinkedHashSet<>();
            for(int i=0;i<ids.length()&&selected.size()<3;i++){
                long id=ids.optLong(i,0);
                Entry match=find(id);
                if(match!=null&&!genericTag(match.name))selected.add(id);
            }
            // Route any proposed new theme through the 5-note candidate auto-promotion pool (never instant creation).
            String candidate=result.optString("candidate",result.optString("new","")).trim();
            if(!candidate.isEmpty()){
                long promotedOrMatched=recordCandidateAndMaybePromote(d,candidate,note);
                if(promotedOrMatched>0&&selected.size()<3)selected.add(promotedOrMatched);
            }
            d.delete("note_tags","note=? AND manual=0",new String[]{""+note});
            for(long id:selected)d.execSQL("INSERT OR IGNORE INTO note_tags(note,tag,manual) SELECT ?,?,0 WHERE NOT EXISTS(SELECT 1 FROM tag_excluded WHERE note=? AND tag=?)",new Object[]{note,id,note,id});
            String summary=result.optString("summary","").trim();
            if(summary.length()>300)summary=summary.substring(0,300);
            d.execSQL("INSERT OR REPLACE INTO tag_state(note,summary,done) VALUES(?,?,1)",new Object[]{note,summary});
            write.success();
            return true;
        }
    }}

    synchronized boolean applyMissing(long note,String body,long epoch,JSONObject result)throws Exception{synchronized(store){if(!tags(note).isEmpty())return false;return apply(note,body,epoch,result);}}

    /** Batch-apply classification results for up to 12 notes in one transaction. */
    synchronized int applyBatch(Map<Long,String> expectedBodies,long expectedEpoch,JSONArray items)throws Exception{synchronized(store){
        int applied=0;
        SQLiteDatabase d=db();try(StoreChanges.Write write=store.changes.begin(d)){
            if(expectedEpoch!=epoch())return 0;
            for(int k=0;k<items.length();k++){
                JSONObject item=items.optJSONObject(k);
                if(item==null)continue;
                long noteId=item.optLong("note",0);
                String expectedBody=expectedBodies.get(noteId);
                if(expectedBody==null)continue;
                Store.Note n=store.get(noteId);
                if(n==null||store.isTrashed(noteId)||!StabilityRules.meaningful(n.body)||!n.body.equals(expectedBody))continue;
                JSONArray ids=item.optJSONArray("ids");
                if(ids==null)ids=new JSONArray();
                LinkedHashSet<Long> selected=new LinkedHashSet<>();
                for(int i=0;i<ids.length()&&selected.size()<3;i++){
                    long id=ids.optLong(i,0);
                    Entry match=find(id);
                    if(match!=null&&!genericTag(match.name))selected.add(id);
                }
                String candidate=item.optString("candidate",item.optString("new","")).trim();
                if(!candidate.isEmpty()){
                    long promotedOrMatched=recordCandidateAndMaybePromote(d,candidate,noteId);
                    if(promotedOrMatched>0&&selected.size()<3)selected.add(promotedOrMatched);
                }
                d.delete("note_tags","note=? AND manual=0",new String[]{""+noteId});
                for(long id:selected)d.execSQL("INSERT OR IGNORE INTO note_tags(note,tag,manual) SELECT ?,?,0 WHERE NOT EXISTS(SELECT 1 FROM tag_excluded WHERE note=? AND tag=?)",new Object[]{noteId,id,noteId,id});
                String summary=item.optString("summary","").trim();
                if(summary.length()>300)summary=summary.substring(0,300);
                d.execSQL("INSERT OR REPLACE INTO tag_state(note,summary,done) VALUES(?,?,1)",new Object[]{noteId,summary});
                applied++;
            }
            if(applied>0)store.notifyNotionChange();
            write.success();
            return applied;
        }
    }}

    synchronized String pool()throws Exception{JSONArray a=new JSONArray();for(Entry e:tags())a.put(new JSONObject().put("id",e.id).put("name",e.name).put("count",e.count).put("protected",protectedTag(e)));return a.toString();}
    synchronized String optimizeData()throws Exception{JSONArray a=new JSONArray();try(Cursor c=db().rawQuery("SELECT s.note,s.summary FROM tag_state s JOIN notes n ON n.id=s.note WHERE n.deleted=0 ORDER BY s.note DESC LIMIT 100",null)){while(c.moveToNext())a.put(new JSONObject().put("id",c.getLong(0)).put("summary",c.getString(1)));}JSONArray examples=new JSONArray();for(Entry e:tags()){try(Cursor c=db().rawQuery("SELECT s.note,s.summary FROM tag_state s JOIN note_tags nt ON nt.note=s.note JOIN notes n ON n.id=s.note WHERE nt.tag=? AND n.deleted=0 ORDER BY s.note ASC LIMIT 2",new String[]{""+e.id})){while(c.moveToNext())examples.put(new JSONObject().put("tag",e.id).put("note",c.getLong(0)).put("summary",c.getString(1)));}if(examples.length()>=60)break;}return new JSONObject().put("pool",new JSONArray(pool())).put("capacity",budget()).put("recent",a).put("examples",examples).toString();}
    synchronized boolean optimize(long expected,JSONObject result)throws Exception{synchronized(store){SQLiteDatabase d=db();try(StoreChanges.Write write=store.changes.begin(d)){if(epoch()!=expected)return false;JSONArray ops=result.getJSONArray("operations");if(ops.length()>30)throw new IllegalArgumentException("优化操作过多");String snap=exportData().toString();long before=processed();for(int i=0;i<ops.length();i++){JSONObject op=ops.getJSONObject(i);String type=op.getString("type");if(type.equals("add")){if(dynamicCount()>=budget())throw new IllegalArgumentException("成长标签容量已满");insertTag(op.getString("name"),false);continue;}long id=op.getLong("id");Entry e=find(id);if(protectedTag(e))throw new IllegalArgumentException("不能修改人工或锁定标签");if(type.equals("rename")){String newName=tagName(op.getString("name"));d.execSQL("INSERT INTO tag_alias(old_tag,new_tag,name) VALUES(?,?,?)",new Object[]{id,id,e.name});d.execSQL("UPDATE tags SET name=? WHERE id=?",new Object[]{newName,id});d.execSQL("UPDATE tag_state SET done=0 WHERE note IN(SELECT note FROM note_tags WHERE tag=?)",new Object[]{id});}else if(type.equals("split")){if(dynamicCount()>=budget())throw new IllegalArgumentException("成长标签容量已满");insertTag(op.getString("name"),false);d.execSQL("UPDATE tag_state SET done=0 WHERE note IN(SELECT note FROM note_tags WHERE tag=?)",new Object[]{id});}else if(type.equals("merge")){long to=op.getLong("to");if(id==to||find(to)==null)throw new IllegalArgumentException("无效合并");d.execSQL("INSERT INTO tag_alias(old_tag,new_tag,name) VALUES(?,?,?)",new Object[]{id,to,e.name});d.execSQL("INSERT OR IGNORE INTO note_tags(note,tag,manual) SELECT note,?,0 FROM note_tags nt WHERE tag=? AND NOT EXISTS(SELECT 1 FROM tag_excluded x WHERE x.note=nt.note AND x.tag=?)",new Object[]{to,id,to});d.delete("note_tags","tag=?",new String[]{""+id});d.delete("tag_excluded","tag=?",new String[]{""+id});d.delete("tags","id=?",new String[]{""+id});}else throw new IllegalArgumentException("未知优化操作");}
            if(ops.length()>0){d.execSQL("UPDATE tag_state SET done=0 WHERE note IN(SELECT note FROM tag_state ORDER BY note DESC LIMIT 100)");d.execSQL("DELETE FROM tag_history");d.execSQL("INSERT INTO tag_history(created,snapshot,description) VALUES(?,?,?)",new Object[]{System.currentTimeMillis(),snap,"优化 "+ops.length()+" 项"});changed();number("undo_epoch",epoch());}number("optimized",before);write.success();return true;
        }}}
    // Snapshot export contains classification state and summaries; no credentials.
    private static final String[][] TABLES={{"books","id","name","color","position"},{"book_notes","note","book"},{"tags","id","name","manual","locked","color"},{"note_tags","note","tag","manual"},{"tag_excluded","note","tag"},{"tag_state","note","summary","done"},{"tag_meta","key","value"},{"tag_alias","id","old_tag","new_tag","name"}};
    synchronized JSONObject exportData()throws Exception{synchronized(store){JSONObject root=new JSONObject();for(String[] table:TABLES){JSONArray a=new JSONArray();try(Cursor c=db().query(table[0],Arrays.copyOfRange(table,1,table.length),null,null,null,null,null)){while(c.moveToNext()){JSONObject row=new JSONObject();for(int i=1;i<table.length;i++)row.put(table[i],c.getType(i-1)==Cursor.FIELD_TYPE_INTEGER?c.getLong(i-1):c.getString(i-1));a.put(row);}}root.put(table[0],a);}return root;}}
    static void importData(SQLiteDatabase d,JSONObject root)throws Exception{for(int i=TABLES.length-1;i>=0;i--)d.delete(TABLES[i][0],null,null);for(String[] table:TABLES){JSONArray rows=root.getJSONArray(table[0]);for(int r=0;r<rows.length();r++){JSONObject row=rows.getJSONObject(r);ContentValues values=new ContentValues();for(int i=1;i<table.length;i++){String k=table[i];if(Arrays.asList("name","body","summary","key","value").contains(k))values.put(k,row.getString(k));else values.put(k,row.getLong(k));}if(table[0].equals("books")||table[0].equals("tags")){name(row.getString("name"));if(row.getLong("id")<=0)throw new IllegalArgumentException("分类 ID 无效");}if(table[0].equals("tag_meta")){String metaKey=row.getString("key");String metaValue=row.getString("value");if(metaKey.startsWith("candidate:")||metaKey.startsWith("candidate_seen:")){if(metaValue.isEmpty())throw new IllegalArgumentException("分类候选状态无效");}else{long v=Long.parseLong(metaValue);if(v<0)throw new IllegalArgumentException("分类计数无效");}}d.insertOrThrow(table[0],null,values);}}
        String[] checks={"SELECT count(*) FROM books WHERE id=1 AND name='随记'","SELECT count(*) FROM book_notes WHERE note NOT IN(SELECT id FROM notes) OR book NOT IN(SELECT id FROM books)","SELECT count(*) FROM note_tags WHERE note NOT IN(SELECT id FROM notes) OR tag NOT IN(SELECT id FROM tags)","SELECT count(*) FROM tag_state WHERE note NOT IN(SELECT id FROM notes)","SELECT count(*) FROM tag_excluded WHERE note NOT IN(SELECT id FROM notes) OR tag NOT IN(SELECT id FROM tags)","SELECT count(*) FROM tags WHERE manual NOT IN(0,1) OR locked NOT IN(0,1)","SELECT count(*) FROM note_tags WHERE manual NOT IN(0,1)","SELECT count(*) FROM tag_state WHERE done NOT IN(0,1)","SELECT count(*) FROM note_tags nt JOIN tag_excluded x ON x.note=nt.note AND x.tag=nt.tag"};for(int i=0;i<checks.length;i++)try(Cursor c=d.rawQuery(checks[i],null)){c.moveToFirst();if(c.getInt(0)!=(i==0?1:0))throw new IllegalArgumentException("分类档案关联无效");}}
    synchronized boolean canUndo(){try(Cursor c=db().rawQuery("SELECT 1 FROM tag_history LIMIT 1",null)){return c.moveToFirst()&&epoch()==number("undo_epoch")&&number("undo_epoch")>0;}}
    synchronized boolean undo()throws Exception{synchronized(store){if(!canUndo())return false;SQLiteDatabase d=db();try(StoreChanges.Write write=store.changes.begin(d)){String snap;try(Cursor c=d.rawQuery("SELECT snapshot FROM tag_history ORDER BY id DESC LIMIT 1",null)){if(!c.moveToFirst())return false;snap=c.getString(0);}JSONObject old=new JSONObject(snap);JSONObject current=exportData();for(String key:new String[]{"books","book_notes"})old.put(key,current.getJSONArray(key));long currentEpoch=epoch();importData(d,old);d.execSQL("UPDATE tag_state SET done=0");d.delete("tag_history",null,null);number("undo_epoch",0);number("epoch",currentEpoch+1);number("optimized",processed());write.success();return true;}}}
}
