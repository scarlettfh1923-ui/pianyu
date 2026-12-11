package com.pianyu.notes;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import java.nio.charset.StandardCharsets;
import org.json.*;
final class Archive {
    static void write(Store store,File dir,Map<String,?> drafts,ZipOutputStream zip) throws Exception {
        write(store,dir,drafts,Collections.emptySet(),zip);
    }
    static void write(Store store,File dir,Map<String,?> drafts,Set<Long> pinned,ZipOutputStream zip) throws Exception {
        write(store,dir,drafts,pinned,Collections.emptySet(),zip);
    }
    static void write(Store store,File dir,Map<String,?> drafts,Set<Long> pinned,Set<Long> wereadNotes,ZipOutputStream zip) throws Exception {
        byte[] json;
        Set<String> audio=new LinkedHashSet<>(),images=new LinkedHashSet<>();
        Set<Long> ids=new HashSet<>();
        synchronized(store){
            android.database.sqlite.SQLiteDatabase db=store.getWritableDatabase();
            db.beginTransaction();
            try{
                JSONObject root=new JSONObject().put("schema",2).put("complete_media",true)
                        .put("exported",System.currentTimeMillis());
                Map<Long,List<String>> history=new HashMap<>();
                try(android.database.Cursor c=db.rawQuery("SELECT note,body FROM revisions ORDER BY id DESC",null)){
                    while(c.moveToNext())history.computeIfAbsent(c.getLong(0),key->new ArrayList<>()).add(c.getString(1));
                }
                JSONArray notes=new JSONArray();
                for(boolean trash:new boolean[]{false,true}){
                    for(Store.Note n:store.notes(0,"",false,trash,0)){
                        ids.add(n.id);
                        List<String> revisions=history.remove(n.id);
                        if(revisions==null)revisions=Collections.emptyList();
                        notes.put(new JSONObject().put("id",n.id).put("created",n.created)
                            .put("updated",n.updated).put("original",n.original).put("body",n.body)
                            .put("transcript",n.transcript).put("polished",n.polished).put("audio",n.audio)
                            .put("duration",n.duration).put("starred",n.starred).put("deleted",trash)
                            .put("revisions",new JSONArray(revisions)));
                        if(!n.audio.isEmpty())audio.add(n.audio);
                        for(String value:new String[]{n.original,n.body,n.transcript,n.polished})
                            images.addAll(NoteImages.referenced(value));
                        for(String revision:revisions)images.addAll(NoteImages.referenced(revision));
                    }
                }
                root.put("notes",notes).put("knowledge",new Knowledge(store).exportData());
                JSONObject texts=new JSONObject(),contexts=new JSONObject();
                for(Map.Entry<String,?> e:drafts.entrySet()){
                    if(e.getKey().startsWith(DraftState.PREFIX)){
                        String key=e.getKey().substring(DraftState.PREFIX.length());
                        if(drafts.containsKey(key))contexts.put(key,e.getValue());
                    }else texts.put(e.getKey(),e.getValue());
                }
                root.put("drafts",texts).put("draft_context",contexts);
                for(Object draft:drafts.values())if(draft instanceof String)
                    images.addAll(NoteImages.referenced((String)draft));
                JSONArray insights=new JSONArray();
                for(Store.Insight i:store.insights()){
                    if(!InsightPresentation.supportsPeriod(i.period))throw new IOException("无法备份未识别的洞察类型 "+i.period);
                    insights.put(new JSONObject().put("id",i.id).put("period",i.period)
                            .put("created",i.created).put("text",i.text));
                }
                root.put("insights",insights);
                JSONArray tasks=new JSONArray();
                for(Store.Task t:store.tasks())tasks.put(new JSONObject().put("id",t.id)
                        .put("note",t.note).put("created",t.created).put("text",t.text)
                        .put("done",t.done).put("due",t.due));
                root.put("tasks",tasks);
                if(pinned!=null&&!pinned.isEmpty())root.put("pinned",new JSONArray(pinned));
                Map<String,Long> sources=store.readingSources();
                Set<Long> imported=new LinkedHashSet<>(sources.values());
                if(wereadNotes!=null)imported.addAll(wereadNotes);
                imported.retainAll(ids);
                root.put("weread_notes",new JSONArray(imported));
                root.put("weread_sources",new JSONObject(sources));
                json=root.toString().getBytes(StandardCharsets.UTF_8);
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
        }
        long total=json.length;
        if(total>ArchiveInput.MAX_JSON||!ArchiveInput.withinEntryLimit(audio.size(),images.size()))
            throw new IOException("档案超过当前版本恢复容量限制");
        Map<String,Long> media=new LinkedHashMap<>();
        for(String name:audio){
            if(!ArchiveInput.audioName(name))throw new IOException("无效录音文件名");
            File file=new File(dir,"audio/"+name);
            if(!file.isFile()||file.length()>ArchiveInput.MAX_AUDIO||!ArchiveInput.validAudio(file,name))
                throw new IOException("无效或缺失录音："+name);
            media.put("audio/"+name,file.length());
        }
        for(String name:images){
            File file=new File(dir,"images/"+name);
            if(!ArchiveInput.validImage(file,name))throw new IOException("图片缺失或无效，未生成完整备份："+name);
            media.put("images/"+name,file.length());
        }
        for(long length:media.values())total+=length;
        if(total>ArchiveInput.MAX_TOTAL)throw new IOException("档案超过当前版本恢复容量限制");
        zip.putNextEntry(new ZipEntry("archive.json"));
        zip.write(json);
        zip.closeEntry();
        byte[] buffer=new byte[32768];
        for(Map.Entry<String,Long> item:media.entrySet()){
            zip.putNextEntry(new ZipEntry(item.getKey()));
            long remaining=item.getValue();
            try(InputStream in=new FileInputStream(new File(dir,item.getKey()))){
                int n;
                while((n=in.read(buffer))!=-1){
                    remaining-=n;
                    if(remaining<0)break;
                    zip.write(buffer,0,n);
                }
            }
            if(remaining!=0)throw new IOException("导出时附件发生变化，请重新备份");
            zip.closeEntry();
        }
    }
}
