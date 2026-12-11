package com.pianyu.notes;
import android.content.*;
import android.database.sqlite.SQLiteDatabase;
import java.io.*;
import java.util.*;
import org.json.*;

/** Restore only to an empty installation; preserve original IDs and never overwrite files. */
final class Restore {
    static int read(Store store,File dir,File cache,SharedPreferences drafts,InputStream in)throws Exception{
        return read(store,dir,cache,drafts,null,in);
    }
    static int read(Store store,File dir,File cache,SharedPreferences drafts,SharedPreferences pinnedPrefs,InputStream in)throws Exception{
        return read(store,dir,cache,drafts,pinnedPrefs,null,in);
    }
    static int read(Store store,File dir,File cache,SharedPreferences drafts,SharedPreferences pinnedPrefs,SharedPreferences wereadPrefs,InputStream in)throws Exception{
        return read(store,dir,cache,drafts,pinnedPrefs,wereadPrefs,in,new ArrayList<>());
    }
    static int read(Store store,File dir,File cache,SharedPreferences drafts,SharedPreferences pinnedPrefs,
                    SharedPreferences wereadPrefs,InputStream in,List<String> warnings)throws Exception{
        File stage=new File(cache,"restore-"+UUID.randomUUID());List<File> copied=new ArrayList<>();boolean committed=false;
        try{
            ArchiveInput.Result archive=ArchiveInput.read(in,stage);JSONObject root=new JSONObject(archive.json);
            if(root.getInt("schema")!=1&&root.getInt("schema")!=2)throw new IOException("不支持此档案版本");
            JSONArray notes=root.getJSONArray("notes"),insights=root.getJSONArray("insights"),tasks=root.getJSONArray("tasks");JSONObject saved=root.getJSONObject("drafts");
            Set<Long> ids=new HashSet<>();Set<String> referenced=new HashSet<>(),referencedImages=new HashSet<>();Map<String,String> draftMap=new HashMap<>();
            for(int i=0;i<notes.length();i++){JSONObject n=notes.getJSONObject(i);long id=n.getLong("id");if(id<=0||!ids.add(id))throw new IOException("重复或无效笔记 ID");String audio=n.getString("audio");if(!audio.isEmpty()){if(!ArchiveInput.audioName(audio)||!archive.audio.contains(audio))throw new IOException("笔记录音缺失");if(audio.endsWith(".wav"))n.put("duration",StabilityRules.durationFromWav(new File(stage,audio).length()));referenced.add(audio);}}
            for(int i=0;i<notes.length();i++){JSONObject n=notes.getJSONObject(i);for(String field:new String[]{"original","body","transcript","polished"})referencedImages.addAll(NoteImages.referenced(n.optString(field,"")));JSONArray revisions=n.getJSONArray("revisions");for(int j=0;j<revisions.length();j++)referencedImages.addAll(NoteImages.referenced(revisions.getString(j)));}if(!referenced.equals(archive.audio))throw new IOException("档案中有未关联录音");
            List<String> rescued=new ArrayList<>();
            JSONObject contexts=root.optJSONObject("draft_context");
            for(Iterator<String> it=saved.keys();it.hasNext();){
                String k=it.next();
                if(!k.matches("draft_(0|[1-9][0-9]{0,18})"))throw new IOException("无效草稿键");
                long id=Long.parseLong(k.substring(6));
                String text=saved.getString(k);
                if(id!=0&&!ids.contains(id)){
                    if(!Core.blank(text))rescued.add("【旧档草稿 #"+id+"】\n"+text);
                }else if(id!=0||!Core.blank(text)||(contexts!=null&&contexts.has(k))){
                    draftMap.put(k,text);
                    if(contexts!=null&&contexts.has(k)){
                        String raw=contexts.getString(k);
                        JSONObject context=new JSONObject(raw);
                        if(context.optLong("book",1)<=0||context.optInt("cursor",0)<0)throw new IOException("草稿属性无效");
                        draftMap.put(DraftState.PREFIX+k,raw);
                    }
                }
            }
            if(!rescued.isEmpty()){
                String base=draftMap.getOrDefault("draft_0","");
                draftMap.put("draft_0",(base.isEmpty()?"":base+"\n")+String.join("\n",rescued));
                warnings.add(rescued.size()+" 份失去关联的旧草稿已保留在新建笔记中");
            }
            // Drafts are parsed before validating image references; otherwise draft-only images are rejected.
            for(String draft:draftMap.values())referencedImages.addAll(NoteImages.referenced(draft));
            if(!referencedImages.containsAll(archive.images))throw new IOException("档案中有未关联图片");
            if(!archive.images.containsAll(referencedImages)){
                if(root.optBoolean("complete_media",false))throw new IOException("备份图片缺失，请检查原始档案");
                warnings.add("旧档缺少 "+(referencedImages.size()-archive.images.size())+" 张图片，已保留原文和图片引用，请保留原设备");
            }
            JSONObject sources=root.optJSONObject("weread_sources");
            Set<String> imported=new LinkedHashSet<>();
            JSONArray wr=root.optJSONArray("weread_notes");
            if(wr!=null)for(int i=0;i<wr.length();i++){
                long id=wr.optLong(i,0);
                if(ids.contains(id))imported.add(String.valueOf(id));
            }
            synchronized(store){SQLiteDatabase db=store.getWritableDatabase();db.beginTransaction();try{
                for(String table:new String[]{"notes","revisions","insights","tasks"})if(android.database.DatabaseUtils.queryNumEntries(db,table)>0)throw new IOException("仅支持恢复到空白资料库，请先导出当前资料并使用新安装");
                if(android.database.DatabaseUtils.queryNumEntries(db,"books")>1)throw new IOException("当前已有笔记本，请使用空白资料库恢复");
                // Only allow locked foundation tags created on first launch.
                if(android.database.DatabaseUtils.queryNumEntries(db,"note_tags")>0
                        ||android.database.DatabaseUtils.queryNumEntries(db,"tag_excluded")>0
                        ||android.database.DatabaseUtils.queryNumEntries(db,"tag_state")>0)
                    throw new IOException("当前已有分类关联，请使用空白资料库恢复");
                try(android.database.Cursor tagRows=db.rawQuery("SELECT name,manual,locked FROM tags",null)){
                    while(tagRows.moveToNext())if(tagRows.getInt(1)!=0||tagRows.getInt(2)!=1||!Knowledge.foundation(tagRows.getString(0)))
                        throw new IOException("当前已有自定义或成长标签，请使用空白资料库恢复");
                }
                // Schema 2 import replaces seeded rows with archived tag IDs; schema 1 retains them.
                for(Map.Entry<String,?> e:drafts.getAll().entrySet()){
                    if(!e.getKey().equals("draft_0")||!Core.blank(String.valueOf(e.getValue())))
                        throw new IOException("当前存在草稿，请先保存或清除");
                }
                File audioDir=new File(dir,"audio");if(!audioDir.isDirectory()&&!audioDir.mkdirs())throw new IOException("无法创建录音目录");
                for(String name:referenced){File dest=new File(audioDir,name);if(!dest.createNewFile())throw new IOException("录音文件已存在，恢复已取消");copied.add(dest);try(InputStream source=new FileInputStream(new File(stage,name));OutputStream out=new FileOutputStream(dest)){byte[] b=new byte[8192];int n;while((n=source.read(b))!=-1)out.write(b,0,n);}}
                File imageDir=new File(dir,"images");if(!referencedImages.isEmpty()&&!imageDir.isDirectory()&&!imageDir.mkdirs())throw new IOException("无法创建图片目录");for(String name:archive.images){File dest=new File(imageDir,name);if(!dest.createNewFile())throw new IOException("图片已存在，恢复已取消");copied.add(dest);try(InputStream source=new FileInputStream(new File(stage,"image-"+name));OutputStream out=new FileOutputStream(dest)){byte[] b=new byte[8192];int count;while((count=source.read(b))!=-1)out.write(b,0,count);}}
                for(int i=0;i<notes.length();i++){JSONObject n=notes.getJSONObject(i);ContentValues v=new ContentValues();for(String k:new String[]{"id","created","updated","duration"})v.put(k,n.getLong(k));for(String k:new String[]{"original","body","transcript","polished","audio"})v.put(k,n.getString(k));for(String k:new String[]{"starred","deleted"})v.put(k,n.getBoolean(k)?1:0);db.insertOrThrow("notes",null,v);JSONArray revisions=n.getJSONArray("revisions");for(int j=revisions.length()-1;j>=0;j--){ContentValues r=new ContentValues();r.put("note",n.getLong("id"));r.put("created",n.getLong("updated"));r.put("body",revisions.getString(j));db.insertOrThrow("revisions",null,r);}}
                for(int i=0;i<insights.length();i++){JSONObject n=insights.getJSONObject(i);ContentValues v=new ContentValues();v.put("id",positive(n));v.put("created",n.getLong("created"));int p=n.getInt("period");if(!InsightPresentation.supportsPeriod(p))throw new IOException("无效洞察周期");v.put("period",p);v.put("text",n.getString("text"));db.insertOrThrow("insights",null,v);}
                for(int i=0;i<tasks.length();i++){JSONObject n=tasks.getJSONObject(i);ContentValues v=new ContentValues();v.put("id",positive(n));v.put("created",n.getLong("created"));long note=n.getLong("note");if(note!=0&&!ids.contains(note))throw new IOException("行动关联笔记不存在");v.put("note",note);v.put("text",n.getString("text"));v.put("done",n.getBoolean("done")?1:0);v.put("due",Math.max(0,n.optLong("due",0)));db.insertOrThrow("tasks",null,v);}
                if(root.getInt("schema")==2){
                    JSONObject knowledge=root.getJSONObject("knowledge");
                    JSONArray excluded=knowledge.getJSONArray("tag_excluded");
                    int stale=0;
                    for(int i=excluded.length()-1;i>=0;i--){
                        if(!ids.contains(excluded.getJSONObject(i).getLong("note"))){excluded.remove(i);stale++;}
                    }
                    if(stale>0)warnings.add("已跳过 "+stale+" 条已删除笔记的标签排除记录");
                    Knowledge.importData(db,knowledge);
                }
                if(sources!=null)for(Iterator<String> it=sources.keys();it.hasNext();){
                    String key=it.next();
                    long note=sources.getLong(key);
                    if(!(key.startsWith("bm_")||key.startsWith("rv_"))||!ids.contains(note))
                        throw new IOException("读书来源关联无效");
                    db.execSQL("INSERT INTO weread_sources(source,note) VALUES(?,?)",new Object[]{key,note});
                    imported.add(String.valueOf(note));
                }
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}committed=true;}
            SharedPreferences.Editor edit=drafts.edit();
            for(Map.Entry<String,String> e:draftMap.entrySet())edit.putString(e.getKey(),e.getValue());
            if(!edit.commit())warnings.add("草稿未写入磁盘，请保留原档案");
            if(pinnedPrefs!=null&&root.has("pinned")){
                JSONArray pins=root.optJSONArray("pinned");
                if(pins!=null){
                    SharedPreferences.Editor pe=pinnedPrefs.edit();
                    for(int i=0;i<pins.length();i++){
                        long id=pins.optLong(i,0);
                        if(ids.contains(id))pe.putBoolean("p_"+id,true);
                    }
                    if(!pe.commit())warnings.add("置顶信息写入失败，请保留原档案");
                }
            }
            if(wereadPrefs!=null){
                Set<String> keys=sources==null?Collections.emptySet():store.readingSources().keySet();
                if(!wereadPrefs.edit().putStringSet("note_ids",imported).putStringSet("synced_keys",keys).commit())
                    warnings.add("读书标记写入失败，请保留原档案");
            }
            return notes.length();
        }finally{if(!committed)for(File f:copied)f.delete();File[] fs=stage.listFiles();if(fs!=null)for(File f:fs)f.delete();stage.delete();}
    }
    private static long positive(JSONObject n)throws Exception{long id=n.getLong("id");if(id<=0)throw new IOException("无效 ID");return id;}
}
