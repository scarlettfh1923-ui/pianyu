package com.pianyu.notes;

import android.content.SharedPreferences;
import android.database.sqlite.SQLiteDatabase;
import org.json.*;
import java.util.*;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;

/** Edit metadata is stored atomically with its text. The draft_N keys stay readable by older builds. */
final class DraftState {
    static final String PREFIX="context_";
    final Set<Long> originalTags=new LinkedHashSet<>(), tags=new LinkedHashSet<>();
    long book=1;
    int cursor=Integer.MAX_VALUE;
    String base="";
    static String digest(String text){
        try{
            byte[] hash=MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            return java.util.Base64.getEncoder().encodeToString(hash);
        }catch(java.security.NoSuchAlgorithmException unavailable){throw new AssertionError(unavailable);}
    }
    static DraftState read(SharedPreferences prefs,String key,Store.Note note,Knowledge k,long defaultBook){
        DraftState state=new DraftState();
        state.book=defaultBook;
        if(note!=null){
            state.base=digest(note.body);
            for(Knowledge.Entry e:k.tags(note.id))state.originalTags.add(e.id);
        }
        state.tags.addAll(state.originalTags);
        String raw=prefs.contains(key)?prefs.getString(PREFIX+key,""):"";
        if(!raw.isEmpty())try{
            JSONObject json=new JSONObject(raw);
            state.book=json.optLong("book",defaultBook);
            state.cursor=Math.max(0,json.optInt("cursor",Integer.MAX_VALUE));
            String previous=json.optString("base","");
            if(note!=null&&!previous.isEmpty())state.base=previous;
            Set<Long> existing=new HashSet<>();
            for(Knowledge.Entry t:k.tags())existing.add(t.id);
            apply(json.optJSONArray("removed"),existing,state.tags,false);
            apply(json.optJSONArray("added"),existing,state.tags,true);
        }catch(JSONException malformed){ /* the text is independent of optional metadata */ }
        return state;
    }
    private static void apply(JSONArray ids,Set<Long> available,Set<Long> tags,boolean add){
        if(ids==null)return;
        for(int i=0;i<ids.length();i++){
            long id=ids.optLong(i);
            if(available.contains(id)){if(add)tags.add(id);else tags.remove(id);}
        }
    }
    private static Set<Long> difference(Set<Long> a,Set<Long> b){
        Set<Long> delta=new LinkedHashSet<>(a);delta.removeAll(b);return delta;
    }
    String encode(){
        try{
            return new JSONObject().put("book",book).put("cursor",cursor).put("base",base)
                    .put("added",new JSONArray(difference(tags,originalTags)))
                    .put("removed",new JSONArray(difference(originalTags,tags))).toString();
        }catch(JSONException impossible){throw new IllegalStateException(impossible);}
    }
    static final class Changed extends RuntimeException {}
    /** Lock in Knowledge -> Store order, like Knowledge.apply. A tag failure must roll back the note too. */
    long save(Store store,Knowledge k,long id,String text,boolean copy){
        synchronized(k){synchronized(store){
            SQLiteDatabase db=store.getWritableDatabase();
            try(StoreChanges.Write write=store.changes.begin(db)){
                long target=id;
                if(id==0||copy){
                    long dest=copy?k.book(id).id:book;
                    boolean exists=false;
                    for(Knowledge.Entry entry:k.books())if(entry.id==dest){exists=true;break;}
                    if(!exists)throw new IllegalStateException("笔记本不存在");
                    Store.Note created=new Store.Note();created.original=created.body=text;
                    target=store.saveNewInBook(created,dest);
                }else{
                    Store.Note current=store.get(id);
                    if(current==null||store.isTrashed(id))throw new IllegalStateException("笔记不可编辑");
                    if(!current.body.equals(text)&&!digest(current.body).equals(base))throw new Changed();
                    if(!current.body.equals(text)&&!store.editBody(id,text))throw new IllegalStateException("笔记不可编辑");
                }
                for(long tag:copy?tags:difference(tags,originalTags))k.attach(target,tag,true);
                if(!copy)for(long tag:difference(originalTags,tags))k.attach(target,tag,false);
                write.success();
                return target;
            }
        }}
    }
}
